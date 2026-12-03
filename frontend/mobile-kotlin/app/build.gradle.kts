import java.util.Properties

plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
 namespace = "pe.rupi.mobile"
 compileSdk = 36
 defaultConfig {
  applicationId = "pe.rupi.mobile"; minSdk = 26; targetSdk = 36; versionCode = 1; versionName = "0.1.0"
  // Servidor Rupi configurable (antes estaba fijo en el código). Se define en gradle.properties
  // (del proyecto o de ~/.gradle) o al compilar: ./gradlew assembleRelease -PrupiServerUrl=https://...
  val localProps = Properties().apply {
   val f = rootProject.file("local.properties")
   if (f.isFile) f.inputStream().use { load(it) }
  }
  val serverUrl = ((project.findProperty("rupiServerUrl") as String?) ?: localProps.getProperty("rupiServerUrl")).orEmpty().trim()
  require(serverUrl.none { it == '"' || it == '\\' }) { "rupiServerUrl no puede llevar comillas ni barras invertidas." }
  buildConfigField("String", "RUPI_SERVER_URL", "\"$serverUrl\"")
  // Enlaces https://<servidor>/mi-camino/... abren la app solo si rupiServerUrl es https; si no, no se declara host
  // (el alias de enlaces queda apagado y apunta a un dominio reservado que nunca resuelve).
  val deepLinkHost = if (serverUrl.startsWith("https://", ignoreCase = true)) {
   serverUrl.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':').lowercase()
  } else ""
  require(deepLinkHost.all { it.isLetterOrDigit() || it == '.' || it == '-' }) { "rupiServerUrl tiene un host inválido." }
  buildConfigField("String", "RUPI_DEEP_LINK_HOST", "\"$deepLinkHost\"")
  manifestPlaceholders["rupiDeepLinkHost"] = deepLinkHost.ifEmpty { "rupi.invalid" }
  manifestPlaceholders["rupiDeepLinksEnabled"] = deepLinkHost.isNotEmpty().toString()
 }
 buildFeatures { buildConfig = true }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 testOptions { unitTests.isReturnDefaultValues = true }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
 implementation("androidx.activity:activity-ktx:1.13.0")
 implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.0")
 implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

 testImplementation("junit:junit:4.13.2")
 testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
 testImplementation("org.json:json:20240303")
}
