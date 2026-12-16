# Analyse der Portionsangaben aus Open Food Facts

Stand: 1. Dezember 2026. Phase 1, basierend auf `origin/main` bei
`dc92ec2b18ee32cc2213f2064cf4494fdd5e738a`.

Die App liest bereits OFF-Portionen, leitet in begrenzten Fällen Portionen aus
Verpackungseinheiten ab und berechnet Nährwerte für frei eingegebene Mengen.
Es fehlen auswählbare Portions-Presets, produktabhängige Vorschläge und eine
Kennzeichnung der Portionsherkunft. Eine fehlende Portion führt nicht automatisch
zu einer auswählbaren 100-g-/100-ml-Portion in der Produktansicht.

Diese Phase dokumentiert den bestehenden Datenfluss und seine Grenzen. Konzept,
Umrechnungswerte und Umsetzung folgen erst nach ausdrücklichem Okay des Nutzers.

## Portionsfelder der OFF API

Die App verwendet `GET /api/v2/product/{barcode}.json` mit einer expliziten
`fields`-Auswahl und der App-Sprache als `lc`. Die folgenden Felder können fehlen;
ihr Vorhandensein im Request garantiert keine Angaben im einzelnen Produkt.

| OFF-Feld | Bedeutung bei OFF | Verwendung in GymMane Scanner |
| --- | --- | --- |
| `serving_size` | Frei eingegebener Portionstext, üblicherweise mit Menge und Einheit. | Metrische Menge parsen und bereinigten Portionsnamen ableiten. |
| `serving_quantity` | Normalisierte Portionsmenge, keine Anzahl von Portionen pro Packung. | Positive endliche Zahl bevorzugt vor der Menge aus dem Freitext lesen. |
| `serving_quantity_unit` | Einheit der normalisierten Portionsmenge: g oder ml. | Bevorzugte Einheit für `serving_quantity`; bei Fehlen aus Text oder Produkteinheit ableiten, zuletzt g. |
| `quantity` | Freitext der gesamten Produktmenge, auch Multipacks oder Stückzahlen. | Einfachen metrischen Inhalt als Hinweis auf die Produkteinheit und als Verpackungs-Gesamtmenge lesen. |
| `product_quantity` | Normalisierte Gesamtmenge des Produkts in g oder ml. | Nur zusammen mit Verpackungsinformationen zur Ermittlung einer einzelnen Einheit nutzen. |
| `product_quantity_unit` | g oder ml für die normalisierte Gesamtmenge. | Wichtigster Hinweis auf die gemeinsame Produkt- und Portionsbasiseinheit. |
| `packagings` | Einzelne Verpackungskomponenten mit Form, Anzahl und gegebenenfalls Inhalt pro Einheit. | Unter Bedingungen einen Behälternamen und eine einzelne Inhaltsmenge ableiten. |
| `nutrition_data_per` | Bezugsbasis der ursprünglich eingegebenen Nährwerttabelle: `100g` oder `serving`. | Angefordert; ausschließlich der Sonderwert `100ml` dient im Code als zusätzlicher ml-Hinweis. Rohwerte werden damit nicht interpretiert. |
| `nutriments.<nutrient>_100g` | Normalisierte Werte pro 100 g, bei Flüssigkeiten pro 100 ml. | Grundlage von `per100`. Es gibt keinen separaten Parser für `*_100ml`. |
| `nutriments.<nutrient>_serving` | Normalisierte Werte für die OFF-Portion. | Grundlage von `perServing`; gegebenenfalls fehlende Werte pro 100 ableiten. |

Die Feldbedeutungen für Portionen stehen im offiziellen
[OFF-Portionsschema](https://raw.githubusercontent.com/openfoodfacts/openfoodfacts-server/main/docs/api/ref/schemas/product_misc.yaml),
die Gesamtmengen im
[OFF-Produktschema](https://raw.githubusercontent.com/openfoodfacts/openfoodfacts-server/main/docs/api/ref/schemas/product_base.yaml).
Die Unterscheidung zwischen normalisierten Nährwerten und Eingabewerten beschreibt das
[OFF-Nährwertschema](https://raw.githubusercontent.com/openfoodfacts/openfoodfacts-server/main/docs/api/ref/schemas/product_nutrition.yaml).
Insbesondere bedeutet `_100g` bei Flüssigkeiten bereits pro 100 ml;
`nutrition_data_per` allein unterscheidet feste und flüssige Produkte nicht.

`nutriments` wird als ganzes Objekt empfangen, aber nur für bekannte Nährstoffe mit
Suffix `100g` und `serving` ausgewertet. Das sind Energie, Eiweiß, Kohlenhydrate,
Fett, Ballaststoffe, Zucker, Natrium, Salz, gesättigte Fettsäuren, Transfette,
einfach und mehrfach ungesättigte Fettsäuren sowie Cholesterin.
`*_prepared_100g`, `*_prepared_serving`, unsuffigierte Nährwerte und `*_value`
werden nicht übernommen. `energy_unit` wird nur für den Fallback `energy_*`
berücksichtigt. OFF beschreibt zubereitete Werte und Eingabewerte gesondert im
[OFF-Nährwertschema](https://raw.githubusercontent.com/openfoodfacts/openfoodfacts-server/main/docs/api/ref/schemas/product_nutrition.yaml).

Quellcode: [OpenFoodFactsApi.kt](app/src/main/java/de/gymmane/scanner/data/OpenFoodFactsApi.kt),
[ProductJson.kt](app/src/main/java/de/gymmane/scanner/data/ProductJson.kt).

## Parsing und Ermittlung einer Portion

`OffServing.read` arbeitet in dieser Reihenfolge:

1. `serving_size` trimmen; leere Texte und der Text `null` gelten als fehlend.
   Mit `Serving.parseQuantity` eine eindeutige metrische Menge suchen.
2. Die Produkteinheit aus `product_quantity_unit`, sonst der einfachen metrischen
   `quantity`, sonst dem Sonderwert `nutrition_data_per == "100ml"` ermitteln.
3. Eine gültige `serving_quantity` mit der ermittelten Portionseinheit bevorzugen,
   sonst die geparste Freitextmenge nutzen. Die Produkteinheit hat für das Ergebnis
   Vorrang vor der Portionseinheit. Ohne jeden Hinweis gilt g.
4. Nur bei gleicher Massen- oder Volumeneinheit die Portionsmenge als
   `nutritionAmount` zur Berechnung zulassen. Es gibt keine Dichteumrechnung.
5. Den Portionstext um metrische Mengen, leere Klammern und Randzeichen bereinigen.
   Beispiel: `1 Stück (30 g)` wird zu Name `1 Stück` und Menge 30 g.
6. Bei bekannter Portionsmenge den bereinigten Namen bevorzugen. Fehlt er, kann
   eine genau gleich große, eindeutig benannte Verpackungseinheit den Namen liefern;
   andernfalls heißt sie `1 Portion`. Der Größenvergleich toleriert 0,001 g/ml.
7. Fehlt der Portionstext vollständig und existiert kein einziger bekannter
   `*_serving`-Nährwert, darf genau eine eindeutige, zur Produkteinheit passende
   Verpackungseinheit die Portionsmenge liefern. Dieser Fallback liefert ausdrücklich
   keine Bezugsmenge zum Rückrechnen unbekannter OFF-Portionsnährwerte.
8. Andernfalls bleiben Menge und Berechnungsbasis unbekannt; ein bereinigter Name
   kann intern trotzdem erhalten bleiben.

Unterstützte metrische Einheiten sind g, kg, mg, ml, cl, dl und l; Mengen werden
auf g oder ml normalisiert. Der Freitextparser akzeptiert Dezimalpunkt und
Dezimalkomma, genau einen metrischen Treffer und keine Multipack-Schreibweise
mit Ziffer vor `x`, `×` oder `*`. Haushaltsmaße, Stückgewichte und Dichten sind
nicht hinterlegt. Strukturierte Zahlen werden mit `toDoubleOrNull` gelesen;
ein String `"30,5"` ist dort ungültig, während Freitext `30,5 g` funktioniert.

Als Behälter erkennt der Code Dose, Flasche, Glas, Becher und Packung anhand einer
festen Liste von OFF-Form-IDs. `shape` darf ein String oder ein Objekt mit `id`
sein. Die Inhaltsmenge stammt bevorzugt aus `quantity_per_unit_value` plus
`quantity_per_unit_unit`, dann `quantity_per_unit`, zuletzt Gesamtmenge geteilt
durch eine positive ganzzahlige `number_of_units`. Mehrdeutige Behälter werden
nicht ausgewählt. `weight_measured`, `weight_specified` und ähnliche
Verpackungsgewichte werden nicht als Lebensmittelmenge verwendet.

Quellcode: [OffServing.kt](app/src/main/java/de/gymmane/scanner/data/OffServing.kt),
[Serving.kt](app/src/main/java/de/gymmane/scanner/domain/Serving.kt).

## Datenmodell und Speicherung

`Product` enthält `servingLabel`, `servingAmount`, eine gemeinsame `unit` mit
`G` oder `ML`, `per100` und `perServing`. `ProductJson.encode/decode` speichert
diese normalisierten Werte im JSON-Payload der SQLite-Tabelle `products`.
Die Datenbankversion ist 1. Der Cache hält maximal 100 nicht manuelle Produkte;
manuelle Produkte sind von dieser Begrenzung ausgenommen.

Nicht gespeichert werden der vollständige OFF-Payload, der ursprüngliche
`serving_size`-Text, die separaten OFF-Einheiten, Gesamtmengen,
Verpackungskomponenten, `nutrition_data_per` und die Herkunft einer abgeleiteten
Portion. Nach dem Einlesen lässt sich deshalb eine OFF-Portion nicht zuverlässig
von einem Verpackungsfallback unterscheiden. Ebenso wird nicht festgehalten,
welcher `per100`-Wert direkt von OFF stammt oder aus `perServing` berechnet wurde.

Kategorien werden als einzelner Anzeigetext gespeichert. Die API fordert
`categories`, lokalisierte `categories_tags_*` und `categories_hierarchy` an;
kanonische Kategorie-IDs als Liste bleiben im Modell nicht erhalten. Es existiert
keine Kategorieauswertung für Portionsvorschläge.

Normale erneute Aufrufe verwenden vorhandene Produkte aus dem Cache, ohne erneuten
OFF-Aufruf. Neue Auswertungsregeln könnten deshalb alte Einträge erst nach
Aktualisierung erreichen. Beim Dekodieren wird auch ein älterer Portionsname um
metrische Mengen bereinigt; neue Quelleninformationen lassen sich daraus nicht
rekonstruieren.

Quellcode: [Product.kt](app/src/main/java/de/gymmane/scanner/domain/Product.kt),
[ProductJson.kt](app/src/main/java/de/gymmane/scanner/data/ProductJson.kt),
[ProductCache.kt](app/src/main/java/de/gymmane/scanner/data/ProductCache.kt),
[ProductRepository.kt](app/src/main/java/de/gymmane/scanner/data/ProductRepository.kt).

## Anzeige und Bedienung

Die Produktansicht startet bei `100 g` beziehungsweise `100 ml`. Der Umschalter
`pro Portion` ist nur aktiviert, wenn eine positive gültige Menge oder mindestens
ein bekannter Portionsnährwert vorhanden ist. Eine Menge allein genügt, auch wenn
sämtliche Nährwerte fehlen. Fehlende Nährwerte erscheinen als `—`; Kopieren ist
für diese Werte deaktiviert. Tatsächliche Nullwerte bleiben sichtbar und kopierbar.

Unter `Portion & Produktdetails` gibt es ein Textfeld für die Bezeichnung und ein
numerisches Feld für die Menge in der feststehenden Produkteinheit. Ändert sich
die Menge, wird eine unveränderte ursprüngliche Bezeichnung auf `1 Portion`
zurückgesetzt. Die Berechnung reagiert sofort auf die Menge; sichtbar werden
Portionswerte bei ausgewähltem Modus `pro Portion`. Eine Namensänderung allein
ändert keine Nährwerte. TL/EL, Glas/Tasse, Scheibe/Stück sind keine auswählbaren
Presets. Auch ein Einheitenwechsel ist in dieser Ansicht nicht vorgesehen.

Ohne Menge verwendet `Serving.name` den Namen `1 Portion`, selbst wenn intern
beispielsweise `2 EL` vorliegt. Bei bekannten `perServing`-Werten kann man diese
trotzdem anzeigen. Ohne Menge und ohne Portionsnährwerte bleibt `pro Portion`
deaktiviert; man kann eine Menge manuell eintragen.

Die Detailfelder liegen in `rememberSaveable` und sind kein dauerhaftes Update
des gespeicherten OFF-Produkts. Beim Senden wird eine Produktkopie mit der
gewählten Menge und Bezeichnung übergeben. `ScannerViewModel.send` speichert
diese Kopie nicht im Produktcache.

Die Oberfläche nutzt deutsche und englische Ressourcen über `T.kt`. Der allgemeine
Hinweis `Open Food Facts · ODbL` nennt die Datenquelle des Produkts; eine Kennzeichnung
wie OFF-Portion, Verpackungseinheit oder Schätzwert existiert nicht.

Quellcode: [ProductScreen.kt](app/src/main/java/de/gymmane/scanner/ui/ProductScreen.kt),
[Components.kt](app/src/main/java/de/gymmane/scanner/ui/Components.kt),
[ScannerViewModel.kt](app/src/main/java/de/gymmane/scanner/ui/ScannerViewModel.kt),
[T.kt](app/src/main/java/de/gymmane/scanner/i18n/T.kt).

## Berechnung und GymMane Import

Beim API-Parsing gilt pro Nährstoff:

- Ein gültiger OFF-Wert `*_100g` hat Vorrang.
- Fehlt er und ist die OFF-Portionsmenge mit passender Einheit bekannt, wird
  `per100 = perServing × 100 / Portionsmenge` berechnet.
- Ohne sichere Portionsmenge findet diese Rückrechnung nicht statt.

Bei der Anzeige liefert `Product.nutrients(false)` unverändert `per100`.
Mit bekannter Menge gilt `Portionswert = per100 × Menge / 100` für alle
modellierten Nährstoffe. Nur wenn die gewählte Menge genau der gespeicherten
Portionsmenge entspricht, ergänzen ursprüngliche `perServing`-Werte fehlende
berechnete Werte. Bei geänderter Menge zählen ausschließlich `per100`-Werte.
Ohne Menge werden direkt `perServing`-Werte zurückgegeben.

Beispiel: Bei 4 g Eiweiß pro 100 g und 150 g Portion werden 6 g angezeigt;
bei einer Änderung auf 200 g sind es 8 g. Liegen ausschließlich 6 g pro Portion
und eine sichere Portionsmenge von 150 g vor, wird zuerst auf 4 g pro 100 g
zurückgerechnet. Ohne diese Portionsmenge sind nur die ursprünglichen 6 g pro
Portion bekannt; 200 g lassen sich daraus nicht berechnen.

Energie wird bevorzugt aus `energy-kcal_*`, sonst aus `energy-kj_* / 4.184`,
zuletzt aus `energy_*` gelesen. Beim letzten Fallback behandelt der Code
`energy_unit == kcal` als kcal, sonst als kJ. Andere Massennährstoffe bleiben
intern in g, einschließlich Natrium und Cholesterin. Zahlen werden zur Anzeige
auf höchstens vier Nachkommastellen gerundet, sprachabhängig mit Komma oder Punkt.

Der GymMane-Import exportiert stets die Basistabelle `per100`, die gewählte Menge
als `grams` und die Einheit über `liquid`. Bei ml enthält `grams` deshalb ein
Volumen. Der UI-Umschalter entscheidet nicht über die exportierte Nährwertbasis.
Ohne Portionsmenge werden 100 g/ml und `1 Portion` exportiert; das ist eine
Bezugsportion, keine geschätzte OFF-Portion. Bei fehlendem Namen oder fehlenden
Pflichtwerten für Energie, Eiweiß, Kohlenhydrate oder Fett führt der Sendeablauf
zur Korrektur. Reine Portionsnährwerte ohne rückrechenbare Menge genügen dafür
nicht. Natrium und Cholesterin werden beim Export in mg umgerechnet.

Quellcode: [ProductJson.kt](app/src/main/java/de/gymmane/scanner/data/ProductJson.kt),
[Product.kt](app/src/main/java/de/gymmane/scanner/domain/Product.kt),
[GymManeImport.kt](app/src/main/java/de/gymmane/scanner/domain/GymManeImport.kt).

## Fehlende und ungewöhnliche Angaben

Die folgenden Ergebnisse sind aus dem aktuellen Code abgeleitet. Sie sind
synthetische Beispiele, keine Stichprobe realer OFF-Produkte. Soweit nicht anders
angegeben, fehlen zusätzliche strukturierte Portions- und Verpackungsangaben.

| Eingabe oder Situation | Aktuelles Ergebnis |
| --- | --- |
| Portion fehlt, ist leer oder nur Whitespace; nur `*_100g` vorhanden | Keine Portionsmenge; Standardansicht pro 100, Portion deaktiviert, manuelle Eingabe möglich. Ein eindeutiger Verpackungsfallback kann eine Menge liefern. |
| `1 Stück (30 g)` | Menge 30 g, Name `1 Stück`, Berechnung aus `per100` möglich. |
| `2 Stück (30 g)` | Menge 30 g für beide Stücke zusammen; keine Teilung durch zwei. |
| `2 EL` oder `1 Stück` | Name intern erhalten, Menge unbekannt. Keine Umrechnung in g/ml; UI verwendet ohne Menge `1 Portion`. |
| `2 EL (30 ml)` | Menge 30 ml und Name `2 EL`, sofern keine widersprechende Produkteinheit vorliegt. |
| `0,5 l` oder `25 cl` | 500 beziehungsweise 250 ml; mangels zusätzlichem Namen `1 Portion`. |
| `2 x 60 g` | Freitextmenge und Name verworfen; keine automatische Gesamtportion. Eine zusätzlich vorhandene gültige `serving_quantity` kann trotzdem eine Menge liefern. |
| `30 g / 40 ml` | Zwei metrische Treffer: keine eindeutige Menge aus dem Text. |
| `1 oz`, `1 cup`, `2 tbsp` | Keine unterstützte metrische Menge. |
| `serving_quantity` ist 0, negativ, nicht endlich oder unlesbar | Strukturierter Wert verworfen; gültiger Freitext kann einspringen. |
| Produkteinheit ml, Portionsangabe `30 g` | Keine Portionsmenge für die Berechnung, keine automatische g/ml-Umrechnung. Vorhandene ursprüngliche Portionsnährwerte bleiben verfügbar. |
| Keine Menge, aber `*_serving` vorhanden | Ursprüngliche Portionswerte anzeigbar; keine Ableitung von `per100` und keine Berechnung für eine andere Menge ohne Basistabelle. Verpackungsfallback gesperrt. |
| Gesamtmenge 500 ml ohne passende Verpackungsangaben | Gesamtmenge allein wird nicht zur Portion. |
| Eine Dose, Gesamtmenge 500 ml, kein Portionstext und keine Portionsnährwerte | Verpackungsfallback `1 Dose` mit 500 ml; Nährwerte bei vorhandenen Basiswerten berechenbar. |
| Mehrere unterschiedliche mögliche Behälter | Kein Verpackungsfallback. |
| Fehlende, negative, nicht numerische oder nicht endliche Nährwerte | Werden beim JSON-Parsing zu unbekannt, echte 0 bleibt erhalten. |
| Benutzer gibt 0, negative Zahl, `NaN` oder ungültigen Text als Menge ein | Fehlerzustand; Portion und Senden nicht aktivierbar. Ein leeres Mengenfeld ist dagegen zulässig. |

## Bestehende Grenzen

- **Widersprüchliche OFF-Daten:** Eine gültige strukturierte Portionsmenge gewinnt
  ohne Vergleich mit dem Freitext. Bei widersprüchlichen Nährwerten gewinnt
  `per100`; Abweichungen zu `perServing` werden nicht gemeldet.
- **Einheitenhinweise:** Fehlt `serving_quantity_unit`, wird die Einheit geraten.
  Ohne passende Produkt- oder Portionshinweise gilt g, auch wenn tatsächlich ein
  Getränk vorliegt. Kategorien werden dabei nicht berücksichtigt.
- **Numerische Extremwerte:** Die Eingaben müssen endlich sein, aber die
  Multiplikation/Division in `Nutrients.scaled` prüft das Ergebnis nicht erneut.
  Sehr große Werte oder winzige positive Portionsmengen können überlaufen. Ein
  nicht endliches Ergebnis kann bei `BigDecimal.valueOf` in der Zahlenformatierung
  eine Ausnahme auslösen. Vollständige Absturzfreiheit lässt sich deshalb für
  solche Daten aus dem aktuellen Code nicht ableiten.
- **Grenzen des Freitextparsers:** Zahlwörter, Brüche, Tausendertrennzeichen und
  nicht metrische Einheiten werden nicht umfassend interpretiert. Ein einzelner
  passender metrischer Teiltreffer ist keine vollständige Prüfung des Textes.
- **Cache und Rundung:** `decode` akzeptiert für `servingAmount` auch 0, während
  das API-Parsing positive Mengen verlangt. Sehr kleine gültige Mengen können in
  der UI durch die Formatierung auf vier Nachkommastellen als 0 erscheinen.
- **Herkunft und Kategorien:** Die Normalisierung verliert die benötigten
  Informationen für eine eindeutige Quellenanzeige und stabile Kategoriezuordnung.

Diese Punkte sind Befunde der Analyse und in diesem Branch nicht behoben.

## Vorhandene Tests und Prüfgrenzen

[ApiTests.kt](app/src/test/java/de/gymmane/scanner/ApiTests.kt) prüft unter
anderem die Auswahl der API-Felder.
[ServingTests.kt](app/src/test/java/de/gymmane/scanner/ServingTests.kt) deckt
metrische Portionen, Namen, Behälter, Multipacks, unbekannte Mengen,
Cache-Bereinigung und Rückrechnung ab.
[ProductTests.kt](app/src/test/java/de/gymmane/scanner/ProductTests.kt) deckt
unter anderem fehlende und negative Nährwerte, Nullwerte, kJ, Skalierung,
Portionswerte ohne Gewicht und widersprechende g/ml-Einheiten ab.
[ProductUiTest.kt](app/src/androidTest/java/de/gymmane/scanner/ProductUiTest.kt)
prüft den Wechsel zur bekannten Portion und das Kopierverhalten bei fehlenden Werten.

Für diesen Dokumentationsstand wurden keine Verhaltensänderungen und keine neuen
Tests eingeführt. Die Falltabelle ist eine statische Codeanalyse, kein Testprotokoll.
Kompilierung, Unit-Tests, Android Lint und APK-Erstellung dürfen ausschließlich
im vorhandenen GitHub-Actions-Workflow stattfinden. Dieser führt keine
Android-Instrumentierungstests aus. Das tatsächliche CI-Ergebnis wird beim
Abschluss des Auftrags separat angegeben.

## Offene Entscheidungen für Phase 2

Nach Freigabe müssen insbesondere die Preset-Auswahl, die Grundlage für Gewichts-
und Volumenschätzungen, der Umgang mit fehlender Dichte, die Kategoriezuordnung,
die Kennzeichnung der Herkunft und das Verhalten bei ausschließlich bekannten
Portionsnährwerten geklärt werden. Diese Analyse legt dafür keine neuen
Umrechnungswerte oder Fallback-Regeln fest.
