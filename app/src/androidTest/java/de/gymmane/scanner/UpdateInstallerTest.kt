package de.gymmane.scanner

import android.content.Intent
import androidx.test.platform.app.InstrumentationRegistry
import de.gymmane.scanner.updates.apkInstallIntent
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class UpdateInstallerTest {
    @Test fun installerComponentsMatchBuildChannel() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val packageManager = context.packageManager
        val info = packageManager.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)

        assertEquals(
            BuildConfig.SELF_UPDATES_ENABLED,
            info.requestedPermissions.orEmpty().contains(android.Manifest.permission.REQUEST_INSTALL_PACKAGES)
        )
        assertEquals(
            BuildConfig.SELF_UPDATES_ENABLED,
            packageManager.resolveContentProvider("${context.packageName}.updates", 0) != null
        )
    }

    @Test fun installerReceivesOnlyContentUriWithReadGrant() {
        assumeTrue(BuildConfig.SELF_UPDATES_ENABLED)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, "updates").apply { mkdirs() }
        val file = File(directory, "provider-test.apk")
        try {
            file.writeText("test-only URI fixture")
            val intent = apkInstallIntent(context, file)
            assertEquals(Intent.ACTION_VIEW, intent.action)
            assertEquals("application/vnd.android.package-archive", intent.type)
            assertEquals("content", intent.data!!.scheme)
            assertEquals("${context.packageName}.updates", intent.data!!.authority)
            assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            assertEquals(intent.data, intent.clipData!!.getItemAt(0).uri)
        } finally { file.delete() }
    }

    @Test(expected = IllegalArgumentException::class)
    fun providerDoesNotExposeOtherCacheDirectories() {
        assumeTrue(BuildConfig.SELF_UPDATES_ENABLED)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        apkInstallIntent(context, File(context.cacheDir, "outside-update-cache.txt"))
    }
}
