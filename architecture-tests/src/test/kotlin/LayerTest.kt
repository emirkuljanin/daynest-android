import com.lemonappdev.konsist.api.Konsist
import java.io.File
import org.junit.Assert.*
import org.junit.Test

// ADR 0002. The app's preBuild runs these checks independently of the Android test classpath.
class LayerTest {
    private val base = "com.emirkuljanin.daynest"
    private val scope = Konsist.scopeFromDirectory("app/src/main/kotlin")
    private val boundaries = mapOf(
        "domain" to listOf("android.", "androidx.", "org.json.", "$base.data.", "$base.ui.", "$base.capture."),
        "ui" to listOf("$base.data.", "android.database.", "androidx.sqlite.", "androidx.room."),
        "data" to listOf("$base.ui.", "$base.capture.", "androidx.compose."),
        "capture" to listOf("$base.ui.", "$base.data.", "androidx.compose.", "android.database."),
    )

    @Test fun importsRespectLayers() {
        val errors = mutableListOf<String>()
        boundaries.forEach { (layer, forbidden) ->
            val files = scope.files.filter { it.packagee?.name == "$base.$layer" || it.packagee?.name?.startsWith("$base.$layer.") == true }
            assertTrue("Missing production sources for $layer", files.isNotEmpty())
            for (file in files) {
                for (dependency in file.imports) {
                    if (forbidden.any { dependency.name.startsWith(it) }) {
                        errors += "${file.name} imports ${dependency.name} from $layer"
                    }
                }
            }
        }
        assertTrue(errors.joinToString("\n"), errors.isEmpty())
    }

    @Test fun viewModelsLiveInUiAndFollowNamingConvention() {
        val models = scope.classes().filter { type -> type.parents().any { it.name == "ViewModel" } }
        assertTrue("Expected ViewModel classes", models.isNotEmpty())
        models.forEach {
            assertTrue(it.name, it.name.endsWith("ViewModel"))
            assertTrue(it.name, it.containingFile.packagee?.name?.startsWith("$base.ui") == true)
        }
    }

    @Test fun appDisablesAutomaticBackupAndRequestsNoInternet() {
        val manifest = File("app/src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("android.permission.INTERNET"))
        assertTrue(manifest.contains("android:allowBackup=\"false\""))
    }
}
