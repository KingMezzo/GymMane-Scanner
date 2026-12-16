# Konzept für Portionsauswahl und Nährwertberechnung

Stand: 1. Dezember 2026. Phase 2 auf Basis der
[Analyse aus Phase 1](OFF_PORTIONS_ANALYSIS.md).

Die Produktansicht erhält eine Portionsauswahl mit OFF-Portion, passenden
Haushaltsmaßen, einer Bezugsportion von 100 g/ml und einer eigenen Menge.
Bekannte Mengen berechnen die vorhandenen Nährwerte sofort neu. Fehlt bei einem
Haushaltsmaß das passende Gewicht, ergänzt der Nutzer dieses, bevor gerechnet
wird. Die ursprüngliche OFF-Portion bleibt als eigene Berechnungsbasis erhalten.

Dieses Konzept beschreibt die vorgesehene Umsetzung. App-Code, Oberfläche und
Datenformat sind in Phase 2 unverändert. Phase 3 beginnt nach Freigabe.

## Reihenfolge und Fallback

| Verfügbare Angaben | Vorausgewählte Portion | Weitere Auswahl |
| --- | --- | --- |
| Eindeutige positive OFF-Portionsmenge mit passender Einheit | OFF-Portion, einschließlich des bereinigten Namens | Passende Presets, 100 g/ml, eigene Menge |
| Keine nutzbare OFF-Portion, aber eindeutige bekannte Verpackungseinheit | Bisheriger Verpackungsfallback, separat gekennzeichnet | Passende Presets, 100 g/ml, eigene Menge |
| Weder nutzbare OFF-Portion noch sicherer Verpackungsfallback | 100 g oder 100 ml entsprechend der vorhandenen Nährwertbasis | Passende Presets, eigene Menge |
| Nur OFF-Nährwerte pro Portion, ohne bekannte Portionsmenge | 100 g/ml als Bezugsportion; dafür unbekannte Nährwerte bleiben leer | Zusätzlich die ursprüngliche OFF-Portion mit Hinweis auf unbekannte Menge und ihren bekannten Portionsnährwerten |

Die bisherige anfängliche Anzeige pro 100 g/ml bleibt erhalten. Die Vorauswahl
bestimmt die Menge für den Modus `pro Portion`. Eine bewusste Preset-Auswahl
wechselt zur Portionsansicht, damit die neu berechneten Werte sofort sichtbar
sind. Ein fehlender oder fehlerhafter OFF-Wert blockiert die übrigen Presets nicht.

Eine nutzbare OFF-Menge muss endlich, größer als 0 und eindeutig sein. Bei
widersprüchlichen strukturierten und ausgeschriebenen Mengen wird die OFF-Portion
als unklar behandelt; sie dient nicht zur Rückrechnung. Mengen innerhalb der
bestehenden Toleranz von 0,001 g/ml gelten als gleich. Multipacks und mehrere
unvereinbare Mengen werden weiterhin nicht als eine Portion interpretiert.

Der Verpackungsfallback behält seine bestehenden Schutzregeln: keine Übernahme
von Verpackungsgewicht, keine mehrdeutigen Behälter und keine Verwendung als
Bezugsmenge für OFF-Portionsnährwerte unbekannter Größe.

## Presets und Mengen

| Preset | Festgelegte Grundlage | Verwendung ohne weitere Eingabe |
| --- | --- | --- |
| Teelöffel, TL | 5 ml pro TL | Direkt bei Nährwertbasis ml; bei g erst mit bekanntem Gewicht pro TL |
| Esslöffel, EL | 15 ml pro EL | Direkt bei Nährwertbasis ml; bei g erst mit bekanntem Gewicht pro EL |
| Tasse | App-Vorgabe von ungefähr 250 ml | Direkt bei Nährwertbasis ml; Menge bleibt anpassbar |
| Glas | App-Vorgabe von ungefähr 200 ml | Direkt bei Nährwertbasis ml; Menge bleibt anpassbar |
| Scheibe | Produktspezifisches Gewicht | Bei eindeutig bekannter Scheibenmenge; sonst Gewicht ergänzen |
| Stück | Produktspezifisches Gewicht oder Volumen | Bei eindeutig bekannter Stückmenge; sonst Menge ergänzen |
| 100 g oder 100 ml | 100 Einheiten der vorhandenen Nährwertbasis | Immer wählbar, auch bei unbekannten Nährwerten |
| Eigene Menge | Positive Zahl in g beziehungsweise ml | Nach Eingabe; keine automatische Änderung der Nährwertbasis |

5 ml für TL und 15 ml für EL entsprechen gebräuchlichen angenäherten
Küchenmaßen gemäß
[NIST Metric Kitchen](https://www.nist.gov/pml/owm/metric-si/metric-kitchen/metric-kitchen-cooking-measurement-equivalencies).
Reales Besteck kann davon abweichen. 250 ml pro Tasse und 200 ml pro Glas sind
hier ausdrücklich gewählte App-Vorgaben für ein angenommenes Gefäß, keine
produktbezogenen Messwerte und keine allgemeingültige Gefäßgröße. Diese
Haushaltsmaße werden als ungefähre Mengen gekennzeichnet.

Scheibe und Stück bekommen kein universelles Gewicht. Eine bekannte OFF-Portion
`2 Stück (30 g)` erlaubt die Herleitung von 15 g pro Stück. Dafür werden nur
klar erkannte Stück-/Scheibenbezeichnungen mit positiver ganzzahliger Anzahl
verwendet, einschließlich ihrer deutschen und englischen Varianten. Eine reine
Packungsmenge erlaubt keine solche Herleitung. Eine OFF-Menge `2 EL (30 g)`
erlaubt entsprechend 15 g pro EL; das ist eine Produktangabe, keine allgemeine
Dichteannahme. Unbekannte Formulierungen bleiben unverändert als OFF-Bezeichnung
erhalten und erzeugen keine zusätzliche Zuordnung.

Für benannte Presets gibt es eine positive Anzahl, anfänglich 1, auch mit
Dezimalwerten. Die Portionsmenge ist Anzahl mal Menge pro Einheit. Mengenangaben
im OFF-Freitext bleiben Gesamtmengen der beschriebenen Portion und werden nur
bei einer eindeutig erkannten Anzahl in eine Einzelmenge zerlegt.

## Masse und Volumen

Die Nährwertbasis bleibt eine eigene Eigenschaft des Produkts: pro 100 g oder
pro 100 ml. Auch bei Flüssigkeiten verwendet OFF den Feldsuffix `_100g` für
normalisierte Werte pro 100 ml, siehe
[OFF-Nährwertschema](https://raw.githubusercontent.com/openfoodfacts/openfoodfacts-server/main/docs/api/ref/schemas/product_nutrition.yaml).
Die Preset-Auswahl darf diese Basis nicht umetikettieren.

Bei Produkten mit Basis ml reichen die festgelegten Volumenmaße für die
Berechnung aus. Bei Basis g benötigen TL/EL/Tasse/Glas entweder eine eindeutig
zugeordnete Produktangabe oder eine Nutzereingabe in g pro Maß. Beispielsweise
fragt TL bei einem g-basierten Honig nach dem Gewicht eines TL; die Anzeige
bleibt bis dahin bei unbekannten Portionswerten.

Für die erste Umsetzung wird keine allgemeine Dichtetabelle eingeführt.
Insbesondere erhalten weder Öl und Honig noch alle Gewürze einen gemeinsamen
Umrechnungsfaktor. Die Auswahl der Kategorie bestimmt geeignete Maße, aber keine
Dichte und keine Änderung von g zu ml. Auch die Annahme eines g pro ml für
Getränke wird nicht automatisch verwendet.

Eine Nutzereingabe gilt für dieses Produkt und dieses Maß während der geöffneten
Produktansicht einschließlich Wiederherstellung nach Rotation. Der Wechsel zu
einem anderen Maß überträgt das Gewicht nicht. Die erste Umsetzung speichert
solche Zuordnungen nicht dauerhaft und sendet sie nicht an OFF. Eine erneute
Öffnung beginnt wieder mit den gespeicherten Produktdaten und den App-Vorgaben.

## Produktpassende Vorschläge

Die Zuordnung verwendet kanonische OFF-Kategorie-IDs und vorhandene
übergeordnete Kategorien. Dafür wird `categories_tags` im bestehenden
Produktrequest mit angefordert und als Liste gespeichert; nutzbare IDs aus dem
bereits empfangenen `categories_hierarchy` ergänzen sie. Lokalisierte
Anzeigenamen bleiben unabhängig davon erhalten. Die Struktur dieser Felder
beschreibt das offizielle
[OFF-Kategorienschema](https://raw.githubusercontent.com/openfoodfacts/openfoodfacts-server/main/docs/api/ref/schemas/product_tags.yaml).
Die Zuordnung erfolgt lokal über eine kleine explizite Liste; zusätzliche
Taxonomieabrufe sind nicht erforderlich.

| Erkannte Produktgruppe | Zuerst angebotene Maße |
| --- | --- |
| Öle, Honig, Gewürze | TL, EL |
| Getränke, einschließlich Wasser, Saft, Tee und Kaffee als Getränk | Glas, Tasse |
| Brot, Käse, Wurst | Scheibe, Stück |
| Riegel, Obst | Stück |
| Unbekannte oder nicht eindeutig passende Kategorie | Keine hervorgehobene Haushaltsauswahl; 100 g/ml und eigene Menge zuerst |

Die Regeln arbeiten mit exakten IDs und ihren bekannten Obergruppen, nicht mit
Teilzeichenfolgen im Produktnamen. In Phase 3 werden die verwendeten konkreten
IDs mit OFF-Taxonomie und Fixtures abgeglichen. Breite Gruppen wie Pflanzen,
Milchprodukte oder Snacks reichen allein nicht für einen Treffer. Pulver und
Konzentrate werden nicht allein wegen einer verwandten Getränkekategorie als
fertiges Getränk behandelt.

Bei mehreren treffenden Gruppen werden ihre Vorschläge ohne Duplikate vereinigt,
in der festen Reihenfolge TL, EL, Glas, Tasse, Scheibe, Stück. Die ersten beiden
stehen im Auswahlmenü direkt hinter OFF-/Verpackungsportion; weitere passende
Maße folgen. Die übrigen Haushaltsmaße bleiben über dasselbe Menü erreichbar.
Die Kategorien beeinflussen die Reihenfolge, nicht die Vorauswahl oder die
Sicherheit der Umrechnung. 100 g/ml und eigene Menge sind immer erreichbar.

## Integration in die bestehende Oberfläche

Eine kompakte Portionsauswahl steht unmittelbar beim bestehenden Umschalter
über den Nährwertkarten. Sie verwendet ein Material-3-Auswahlmenü mit Aussehen,
Abständen und Farben der vorhandenen Felder. Die Karten, Navigation, Typografie
und das bestehende Farbkonzept bleiben erhalten. AppTextField, PillSwitch,
Theme und Motion werden weiterverwendet.

Der ausgewählte Eintrag zeigt Bezeichnung und aufgelöste Menge, etwa
`1 Glas · ca. 200 ml`. Darunter steht die Herkunft. Bei fehlender Zuordnung
erscheint stattdessen beispielsweise `Gewicht pro Scheibe in g ergänzen`.
Das notwendige Mengenfeld wird direkt bei der Auswahl sichtbar. Benannte
Presets erlauben dort außerdem die Anzahl. Es gibt keinen zusätzlichen Dialog
und keinen neuen Navigationsschritt.

Die bisherigen Detailfelder für Name und Gesamtmenge bleiben nutzbar. Eine
manuelle Änderung der Gesamtmenge oder des Namens wechselt zu `Eigene Menge`;
die ursprüngliche OFF-Portion bleibt separat auswählbar. Name und Gesamtmenge
werden nicht als neue ursprüngliche OFF-Portion gespeichert.

| Herkunft | Anzeige |
| --- | --- |
| Eindeutige OFF-Portion oder Einzelmenge daraus | Aus Open Food Facts |
| Eindeutiger Behälter aus OFF-Verpackungsdaten | Aus OFF-Verpackungsangaben |
| TL/EL/Tasse/Glas mit App-Volumen | Preset · Schätzwert, dazu `ca.` an der Menge |
| 100 g/ml | Standardmenge |
| Selbst eingegebene Menge oder Zuordnung | Eigene Angabe; bei Haushaltszuordnung zusätzlich ungefähre Menge |
| Alter Cache ohne bekannte Herkunft | Herkunft unbekannt |

Ein OFF-Name wird nicht automatisch zum Qualitätsnachweis: OFF-Daten bleiben
Produktangaben. Benutzertexte werden nicht übersetzt, alle neuen Beschriftungen,
Maße und Hinweise werden über Ressourcen und `T.kt` deutsch und englisch
lokalisiert. Auswahlzustand, Touch-Ziele, Screenreader-Beschriftungen und
reduzierte Animationen folgen den bestehenden Komponenten.

## Berechnung und fehlerhafte Angaben

Es bleibt bei einer gemeinsamen Nährwertberechnung in der bestehenden
Domain-Schicht. Eingaben, Zwischenwerte, Faktoren und Ergebnisse werden auf
Endlichkeit geprüft. Mengen müssen positiv sein; Nährwerte dürfen 0 sein.
Fehlende, negative oder ungültige Nährwerte bleiben unbekannt.

1. Direkte gültige `per100`-Werte haben pro Nährstoff Vorrang.
2. Fehlende Basiswerte dürfen nur aus ursprünglichen OFF-Portionswerten und einer
   bekannten eindeutigen ursprünglichen Portionsmenge abgeleitet werden:
   `Basiswert = OFF-Portionswert / OFF-Portionsmenge × 100`.
3. Für eine aufgelöste Auswahl gilt:
   `Gesamtmenge = Anzahl × Menge pro Maß` und
   `Portionswert = Basiswert / 100 × Gesamtmenge`.
4. Ist die ursprüngliche OFF-Portion ohne Menge ausgewählt, dürfen ihre direkt
   bekannten Portionswerte angezeigt werden. Das weist keiner neuen Menge diese
   Werte zu. Eine nachträgliche Schätzung oder Nutzereingabe erzeugt daraus
   insbesondere keine `per100`-Werte.
5. Fehlende oder überlaufende Ergebnisse erscheinen als `—`; Kopieren ist für
   diese Werte deaktiviert. Rechenschritte werden nicht aus gerundeten
   Anzeigewerten gespeist. Kleine positive Mengen werden so angezeigt, dass sie
   nicht als 0 erscheinen; NaN/Infinity gelangen nicht in die Zahlenformatierung.

Bei einer Auswahl ohne benötigte Mengenangabe werden die vorherigen
Portionswerte sofort entfernt und das Mengenfeld als unvollständig markiert.
Der Wechsel zur Basisansicht bleibt möglich. Bei ausschließlich vorhandenen
OFF-Portionswerten ohne Bezugsmenge bleiben andere Presetwerte unbekannt;
ein Preset erfindet keine fehlenden Nährwerte.

Widersprechende direkte `per100`- und `perServing`-Werte führen weiterhin zu
Vorrang von `per100`; sie werden nicht gemischt oder gemittelt. Die Herkunft der
Portionsmenge behauptet keine Validierung der Nährwerttabelle.

## Datenmodell und Offline Verhalten

Das bestehende Product-Modell wird gezielt um Kategorie-IDs, Portionsherkunft
und die ursprüngliche OFF-Portionsbasis erweitert. Vorhandene `per100`- und
`perServing`-Daten bleiben erhalten. Die ursprüngliche Basis und die aktuelle
Auswahl dürfen nicht über dasselbe veränderliche Mengenfeld repräsentiert werden.
Sonst könnten ursprüngliche Portionsnährwerte versehentlich einer neuen Menge
zugeordnet werden.

Eine kleine Portionsdefinition enthält stabile ID, Art des Maßes, Menge pro
Einheit, g/ml und Herkunft. Die UI-Auswahl enthält Preset-ID, Anzahl und eine
optionale eigene Zuordnung. Festgelegte Presets entstehen lokal aus diesen
Informationen und den Kategorien. Es wird kein zweites Produktrepository und
kein paralleler Rechner eingeführt.

Die zusätzlichen Produktfelder werden optional im bisherigen JSON-Payload
abgelegt. Alte Cache-Einträge erhalten leere Kategorie-IDs und unbekannte
Herkunft; vorhandene Mengen, Nährwerte und manuelle Produkte bleiben erhalten.
Sie erhalten sofort generische Presets, ohne erzwungenen Netzwerkaufruf. Bis zur
expliziten Produktaktualisierung wird alten Einträgen keine OFF-Herkunft
nachträglich zugeschrieben. Das SQLite-Schema muss dafür nicht verändert werden.

Alle Presets und Regeln funktionieren offline. Die Nutzerauswahl bleibt wie
bisher Zustand der Produktansicht und wird nicht automatisch ins Produktmodell
zurückgeschrieben. Ein OFF-Refresh verwirft die bisherige Auswahl und die
vorübergehenden Zuordnungen und beginnt mit den neu empfangenen Produktdaten.

## GymMane Import

Der Import erhält weiterhin eine Basistabelle pro 100 g/ml und separat die
gewählte Gesamtmenge mit dem passenden `liquid`-Wert. Das bestehende
Importprotokoll und die Natrium-/Cholesterinumrechnung bleiben erhalten.
Die gewählte Menge darf niemals zum Nenner ursprünglicher OFF-Portionswerte
werden. Dafür wird erst mit der unveränderten ursprünglichen Basis gerechnet
und anschließend die ausgewählte Exportportion zusammengestellt.

Fehlt die Menge eines ausgewählten Haushaltsmaßes, bleibt Senden deaktiviert;
der Grund steht am Mengenfeld. Eine explizit gewählte Standardmenge 100 g/ml
kann dagegen exportiert werden. Bei fehlenden Pflichtnährwerten bleibt der
vorhandene Korrekturablauf zuständig. Auch `Nur Nährwerte senden` benötigt die
korrekte Basistabelle. Ein ausdrücklich gewähltes unaufgelöstes Preset fällt
beim Senden nicht unbemerkt auf 100 zurück.

Da das Importprotokoll kein Feld für die Herkunft vorsieht, wird bei einem
Haushalts-Schätzwert `ca.` in die exportierte Portionsbezeichnung übernommen,
beispielsweise `1 Glas (ca.)`. Die numerische Menge und die Kennzeichnung
`Preset · Schätzwert` sind bereits vor dem Senden in der App sichtbar.

## Abnahmebeispiele für Phase 3

| Fall | Erwartetes Ergebnis |
| --- | --- |
| Getränk mit Basis ml, keine Portion, 4 g Eiweiß pro 100 ml | Standard 100 ml; Glas vorausgereiht; 1 Glas ergibt ca. 200 ml und 8 g Eiweiß, 2 Gläser 400 ml und 16 g. |
| Getränk mit Basis ml, TL gewählt | 5 ml pro TL; 2 TL ergeben 10 ml; Kennzeichnung als Schätzwert. |
| Honig mit Basis g, kein bekanntes Löffelgewicht | TL/EL vorgeschlagen; TL fragt nach g pro TL. Bis zur Eingabe keine Portionsberechnung. |
| Derselbe Honig, Nutzereingabe 7 g pro TL | 2 TL ergeben 14 g; Kennzeichnung als eigene Zuordnung, keine Umrechnung von 14 ml. |
| Brot ohne Portion oder Stückgewicht | Scheibe zuerst angeboten; Grammzahl erforderlich; Standard 100 g bleibt direkt nutzbar. |
| OFF `2 Stück (30 g)` | Originalportion bleibt 30 g; Preset Stück erhält 15 g pro Stück. Drei Stück ergeben 45 g. |
| OFF nur 6 g Eiweiß pro Portion, sichere Originalmenge 150 g | Basis 4 g pro 100 g; eigene Menge 200 g ergibt 8 g. |
| OFF nur 6 g Eiweiß pro Portion, unbekannte Originalmenge | Originale 6 g anzeigbar; eigene Menge 200 g ergibt unbekannt statt 6 g. |
| Basiswerte fehlen ganz oder teilweise | Bekannte Werte werden skaliert, unbekannte bleiben `—`; echte 0 bleibt 0. |
| Portion widerspricht Produkteinheit oder Freitext | Keine Rückrechnung über diese Portion; Presets verwenden die erhaltene Basis. |
| Leere Kategorie, alter Cache oder Offline-Modus | Generische Presets verfügbar; keine zusätzliche Netzwerkanfrage und kein erfundener Herkunftsnachweis. |
| Menge 0, negativ, NaN, Infinity oder Rechenüberlauf | Keine Formatierungsausnahme, keine veralteten Portionswerte, kein Export ungültiger Ergebnisse. |
| Sprache wechseln, Gerät drehen, reduzierte Animationen | Lokalisierte Beschriftungen, konsistenter Auswahlzustand und vorhandenes Motion-Verhalten. |
| Preset nach OFF-Portion wechseln und an GymMane senden | Neue Menge wird exportiert, ursprüngliche OFF-Berechnungsbasis bleibt erhalten. |

Phase 3 ergänzt dazu passende Domain-, Parsing-, Cache-, Import- und UI-Tests.
Unit-Tests, Android Lint und APK-Erstellung laufen ausschließlich über den
vorhandenen GitHub-Actions-Workflow. Instrumentierungstests benötigen eine
geeignete bereits autorisierte Online-Testumgebung; der aktuelle CI-Workflow
führt sie nicht aus. Workflow-Änderungen sind nicht Bestandteil dieses Konzepts.
