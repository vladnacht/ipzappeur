# IPZappeur Android v1 : plan d'implémentation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Objectif :** livrer l'APK v1 d'IPZappeur, lecteur IPTV gratuit pour Android TV, qui se connecte à un fournisseur Xtream ou M3U, liste les chaînes, zappe, gère les favoris et encaisse les coupures, en restant léger sur une box à 1 Go de RAM.

**Architecture :** une seule application Android, un seul module `app`, une seule activité. Trois couches sans cadre d'injection : `data` (client Xtream, lecteur M3U, cache JSON, préférences DataStore, dépôt de chaînes), `player` (un ExoPlayer unique, politique de reconnexion) et `ui` (Compose for TV : connexion, lecture plein écran avec panneaux, paramètres). Un faux serveur Xtream en Python sert au développement et aux tests ; les tests unitaires sont en JVM pur, sans Robolectric.

**Pile :** Kotlin 2.4, AGP 9.5 avec le Gradle qu'il exige, Compose for TV (`androidx.tv:tv-material` 1.1), Media3 ExoPlayer 1.11, OkHttp 5.5, kotlinx.serialization 1.13, DataStore Preferences 1.3, Coil 3.6, JUnit 4, kotlinx-coroutines-test. Versions stables relevées sur les index Maven le 29 novembre 2026. Java 17 (`/opt/homebrew/opt/openjdk@17`). SDK Android dans `/opt/homebrew/share/android-commandlinetools` (platform 36, build-tools 36.0.0, émulateur, images Android TV disponibles via `sdkmanager`).

**Spec :** `docs/superpowers/specs/2026-11-29-ipzappeur-android-tv-design.md`. Maquette : https://claude.ai/artifact/PEmgiemtehg8D9ZM7JV45w

## Contraintes globales

- `applicationId` et `namespace` : `io.github.vladnacht.ipzappeur`. Nom affiché : « IPZappeur ». Ne jamais changer l'identifiant après la première publication.
- `minSdk 23` (Android 6.0), `compileSdk 37.2`, `targetSdk 36`. Compose BOM figé à 2026.09.00 et DataStore à 1.2.1, les plus récents qui acceptent encore l'API 23. La spec visait d'abord 21 ; les versions actuelles de Compose, Media3 et des bibliothèques AndroidX ont 23 pour plancher, et rester en 21 imposerait des versions de mi-2025 sans correctifs. La spec est mise à jour en conséquence. Aucune dépendance Google Play Services, aucune télémétrie, aucun SDK d'analyse.
- Bibliothèques autorisées : OkHttp, kotlinx.serialization, Coil, Media3, Compose for TV, DataStore, coroutines. Pas de Room, pas de Retrofit, pas de Hilt ou Koin, une seule bibliothèque JSON.
- Tous les textes de l'interface sont en français, dans `res/values/strings.xml`. Aucun texte sous 12 sp. Les tailles de la maquette (pixels 1080p) se divisent par deux en dp et sp.
- Couleurs : fond `#0B0F14`, surfaces `#151B23` et `#1E2733`, séparateurs `#2A3441`, texte `#F2F4F7` et `#A3ADB8`, texte secondaire clair `#CBD3DC`, accent `#FFB020`, alerte `#FF8A65`. Focus : anneau `#F2F4F7` de 2 dp plus fond `#1E2733`.
- Tout est faisable avec flèches, OK (court et long) et Retour. Chiffres, CH+ et CH-, Info et touche jaune sont des raccourcis quand ils existent ; l'aide à l'écran ne les mentionne pas.
- Un seul flux ouvert à la fois : le lecteur est arrêté avant d'ouvrir le suivant. Un seul ExoPlayer, créé une fois, jamais recréé ; `stop()` en arrière-plan, `release()` à la destruction de l'activité.
- Réseau : délai de connexion 10 s, de lecture 20 s. Toute erreur réseau, d'analyse ou de lecture devient un message ou un nouvel essai, jamais un plantage.
- Identifiants du fournisseur : stockés dans DataStore privé, jamais dans les journaux, jamais dans le dépôt, jamais saisis par le constructeur. Les tests utilisent `test` / `test` sur le faux serveur.
- Cibles de performance (spec 7.10), mesurées sur l'émulateur Android TV à 1 Go : mémoire en lecture < 200 Mo (TOTAL PSS), démarrage à froid jusqu'à l'image < 4 s, première image après zapping < 2 s en moyenne, liste de 30 000 chaînes sans saccade visible, zéro plantage et zéro ANR, APK release < 15 Mo.
- Git : chaque commit passe par le skill `conventional-commit` (format `<type>(<scope>): <description>`, scope demandé au propriétaire au premier commit, `ipz` proposé par défaut). Aucune attribution Claude nulle part. Le travail se fait sur une branche créée par le skill depuis `main` ; la PR vers `main` s'ouvre à la tâche 14.

## Points de vigilance

Cas que la spec implique sans les nommer, les plus susceptibles de gêner un utilisateur ; chacun a son test dans la tâche indiquée.

1. L'utilisateur colle une adresse complète (`http://s:8080/player_api.php` ou `.../get.php?username=…`) ou sans schéma : la connexion doit réussir quand même. Test dans la tâche 2 (`normalizeServerUrl`).
2. Le fournisseur renvoie des chaînes dont la catégorie n'existe pas, ou sans numéro, ou sans `stream_id` : la liste s'affiche quand même, sans trou ni plantage. Tests dans les tâches 2 et 4.
3. La liste ne peut pas être rechargée au lancement (serveur en panne) : l'ancienne liste reste utilisable, aucun message bloquant. Test dans la tâche 4 (`refresh` en échec garde l'état).
4. Un fichier M3U avec BOM, fins de ligne Windows, ou des `#EXTINF` sans attributs : il se lit. Tests dans la tâche 3.
5. Un titre EPG en base64 corrompu ou un `exp_date` nul (abonnement sans fin) : affichage brut du titre, et « Sans date d'expiration » au lieu d'un plantage. Tests dans les tâches 5 et 2.

## Structure des fichiers

Racine du projet : `/Users/macuser/Desktop/personal/iptv`. Code sous `app/src/main/kotlin/io/github/vladnacht/ipzappeur/`, tests sous `app/src/test/kotlin/io/github/vladnacht/ipzappeur/`.

- `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `gradlew`, `local.properties` (ignoré), `.gitignore`
- `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/drawable/banner.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` et ses calques
- `App.kt` : `Application`, détient `AppGraph`
- `AppGraph.kt` : singletons paresseux (OkHttp, Json, Prefs, ChannelCache, ChannelRepository, PlayerController, ConnectivityWatcher)
- `MainActivity.kt` : activité unique, touches physiques, cycle de vie du lecteur
- `data/model/Models.kt` : `Channel`, `Category`, `Account`, `Program`, `NowNext`, `Playlist`, `StreamFormat`, constantes de catégories
- `data/xtream/XtreamApi.kt` : `normalizeServerUrl`, `XtreamUrls`, `XtreamJson`, DTO, fonctions `parse*`, `XtreamClient`
- `data/m3u/M3uParser.kt`
- `data/Prefs.kt` : DataStore
- `data/ChannelCache.kt` : fichier JSON
- `data/ChannelRepository.kt` : état en mémoire, filtres, recherche
- `data/epg/Epg.kt` : `parseShortEpg`, `decodeB64`, `EpgCache`
- `data/Text.kt` : `foldAccents`
- `player/ReconnectPolicy.kt`, `player/NumberEntry.kt`, `player/StreamUrlResolver.kt`, `player/ConnectivityWatcher.kt`, `player/PlayerController.kt`
- `ui/theme/Theme.kt`, `ui/AppNav.kt`, `ui/AppViewModel.kt`
- `ui/login/LoginScreen.kt`, `ui/login/LoginViewModel.kt`
- `ui/player/PlayerScreen.kt`, `ui/player/PlayerViewModel.kt`, `ui/player/InfoBar.kt`, `ui/player/InterruptionCard.kt`, `ui/player/ExitConfirm.kt`, `ui/player/NumberOverlay.kt`
- `ui/channels/ChannelListPanel.kt`
- `ui/settings/SettingsScreen.kt`
- `ui/common/LogoTile.kt`, `ui/common/KeyHints.kt`, `ui/common/Focus.kt`
- `tools/fake-xtream/server.py`, `tools/fake-xtream/make-media.sh`, `tools/fake-xtream/README.md`, `tools/fake-xtream/media/` (généré, ignoré)
- `README.md`
- Tests : `XtreamUrlsTest.kt`, `XtreamParseTest.kt`, `M3uParserTest.kt`, `ChannelRepositoryTest.kt`, `EpgTest.kt`, `ReconnectPolicyTest.kt`, `NumberEntryTest.kt`, `StreamUrlResolverTest.kt`

---

### Task 0: dépôt et squelette Gradle qui compile

**Fichiers :**
- Créer : `.gitignore`, `local.properties`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/drawable/banner.xml`, icône adaptative, `App.kt`, `AppGraph.kt`, `MainActivity.kt`, `ui/theme/Theme.kt`
- Test : `app/src/test/kotlin/io/github/vladnacht/ipzappeur/SmokeTest.kt`

**Interfaces :**
- Produit : `class App : Application() { val graph: AppGraph }`, `class AppGraph(app: Application)` vide pour l'instant, `@Composable fun IpzTheme(content: @Composable () -> Unit)`, `object IpzColors` avec les hex des contraintes globales en `Color`.

- [ ] **Étape 1 : initialiser le dépôt**

```bash
cd /Users/macuser/Desktop/personal/iptv && git init -b main
```

`.gitignore` : `.gradle/`, `.kotlin/`, `build/`, `*/build/`, `local.properties`, `.idea/`, `*.iml`, `.DS_Store`, `*.jks`, `*.keystore`, `keystore.properties`, `tools/fake-xtream/media/`, `captures/`.

`local.properties` : `sdk.dir=/opt/homebrew/share/android-commandlinetools`.

- [ ] **Étape 2 : générer le wrapper Gradle depuis la distribution en cache**

```bash
"$(ls -d ~/.gradle/wrapper/dists/gradle-9.3.1-bin/*/gradle-9.3.1)/bin/gradle" wrapper --gradle-version 9.3.1
```

Attendu : `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` et `.properties` créés. Si AGP annonce à l'étape 5 une version minimale de Gradle plus haute que 9.3.1, mettre cette version dans `distributionUrl` de `gradle/wrapper/gradle-wrapper.properties` et relancer.

- [ ] **Étape 3 : écrire la configuration Gradle**

`gradle/libs.versions.toml`, dernières versions stables au 29 novembre 2026 : `agp = "9.5.3"`, `kotlin = "2.4.21"`, `serialization = "1.13.0"`, `coroutines = "1.11.0"`, `composeBom = "2026.11.01"`, `tvMaterial = "1.1.0"`, `activityCompose = "1.13.0"`, `lifecycle = "2.11.1"`, `media3 = "1.11.1"`, `okhttp = "5.5.1"`, `datastore = "1.3.0"`, `coil = "3.6.3"`, `junit = "4.13.2"`. Plugins : `com.android.application`, `org.jetbrains.kotlin.plugin.compose`, `org.jetbrains.kotlin.plugin.serialization`. AGP 9 compile le Kotlin lui-même : ne pas appliquer `org.jetbrains.kotlin.android`. Si une bibliothèque exige un `compileSdk` supérieur à 36, installer la plateforme demandée avec `sdkmanager` et monter `compileSdk` seul. Si la fusion des manifestes refuse `minSdk 23`, s'arrêter et le signaler au propriétaire au lieu de monter le plancher. Bibliothèques : `androidx.compose:compose-bom`, `androidx.compose.ui:ui`, `androidx.compose.foundation:foundation`, `androidx.compose.ui:ui-tooling-preview`, `androidx.tv:tv-material`, `androidx.activity:activity-compose`, `androidx.lifecycle:lifecycle-viewmodel-compose`, `androidx.lifecycle:lifecycle-runtime-compose`, `androidx.media3:media3-exoplayer`, `media3-exoplayer-hls`, `media3-ui`, `com.squareup.okhttp3:okhttp`, `org.jetbrains.kotlinx:kotlinx-serialization-json`, `kotlinx-coroutines-android`, `kotlinx-coroutines-test`, `androidx.datastore:datastore-preferences`, `io.coil-kt.coil3:coil-compose`, `io.coil-kt.coil3:coil-network-okhttp`, `junit:junit`.

`settings.gradle.kts` : `pluginManagement` avec `google()`, `mavenCentral()`, `gradlePluginPortal()` ; `dependencyResolutionManagement` en `FAIL_ON_PROJECT_REPOS` ; `rootProject.name = "IPZappeur"` ; `include(":app")`.

`gradle.properties` : `org.gradle.jvmargs=-Xmx3g`, `android.useAndroidX=true`, `kotlin.code.style=official`, `org.gradle.caching=true`.

`app/build.gradle.kts` : `namespace` et `applicationId` des contraintes, `minSdk 23`, `compileSdk 36`, `targetSdk 36`, `versionCode 1`, `versionName "0.1.0"`, `kotlin { jvmToolchain(17) }`, `buildFeatures { compose = true }`, `release { isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro") }`, `testOptions.unitTests.isReturnDefaultValues = true`.

- [ ] **Étape 4 : manifeste, ressources, activité vide**

Manifeste : `uses-permission INTERNET` et `ACCESS_NETWORK_STATE` ; `uses-feature android.hardware.touchscreen required=false` et `android.software.leanback required=false` ; `application android:name=".App" android:label="@string/app_name" android:banner="@drawable/banner" android:icon="@mipmap/ic_launcher" android:usesCleartextTraffic="true" android:allowBackup="false" android:theme="@style/Theme.IPZappeur"` ; `activity .MainActivity exported=true screenOrientation=landscape configChanges="keyboard|keyboardHidden|screenSize|orientation|uiMode"` avec deux `intent-filter` : `MAIN` + `LAUNCHER`, et `MAIN` + `LEANBACK_LAUNCHER`.

`themes.xml` : `Theme.IPZappeur` parent `android:Theme.Material.NoActionBar` avec `android:windowBackground` `#0B0F14`. `banner.xml` : vecteur 320×180 fond `#0B0F14` avec un rectangle `#FFB020`. Icône adaptative : fond `#0B0F14`, premier plan un triangle `#FFB020` (vecteur). `strings.xml` : `app_name` = `IPZappeur`.

`Theme.kt` : `IpzTheme` enveloppe `androidx.tv.material3.MaterialTheme(colorScheme = darkColorScheme(background, surface, onSurface, primary = accent, …))`. `MainActivity : ComponentActivity`, `setContent { IpzTheme { Text("IPZappeur") } }`.

- [ ] **Étape 5 : test de fumée et build**

`SmokeTest.kt` : `@Test fun gradleRunsTests() = assertEquals(4, 2 + 2)`.

```bash
./gradlew testDebugUnitTest assembleDebug
```

Attendu : `BUILD SUCCESSFUL`, `app/build/outputs/apk/debug/app-debug.apk` présent.

- [ ] **Étape 6 : commit**

Via le skill `conventional-commit` : le skill crée la branche depuis `main` (par exemple `chore(ipz)/android-v1`) et commite `chore(ipz): initialize Android TV project skeleton` avec les docs déjà présentes.

---

### Task 1: faux serveur Xtream pour le développement

**Fichiers :**
- Créer : `tools/fake-xtream/server.py`, `tools/fake-xtream/make-media.sh`, `tools/fake-xtream/README.md`

**Interfaces :**
- Produit : un serveur HTTP Python 3 (bibliothèque standard seulement) qui imite un panel Xtream et un flux cassable. Les tâches 8 à 13 s'y connectent depuis l'émulateur à `http://10.0.2.2:8080` avec `test` / `test`.

- [ ] **Étape 1 : générer les médias de test**

`make-media.sh` (ffmpeg présent dans `/opt/homebrew/bin`) : produit `media/test.ts` (20 s, `testsrc2` 1280×720 à 25 i/s, H.264 `veryfast`, audio `sine` 440 Hz en AAC) et `media/hls/index.m3u8` avec segments de 4 s (`-hls_time 4 -hls_list_size 0`).

```bash
bash tools/fake-xtream/make-media.sh && ffprobe -v error -show_streams tools/fake-xtream/media/test.ts | grep codec_name
```

Attendu : `codec_name=h264` et `codec_name=aac`.

- [ ] **Étape 2 : écrire `server.py`**

Arguments : `--port 8080`, `--channels 30000`, `--media tools/fake-xtream/media`, `--user test`, `--password test`. Routes :

- `GET /player_api.php?username&password` : mauvais identifiants → `{"user_info":{"auth":0}}` ; bons → `user_info` avec `auth: 1`, `status: "Active"`, `exp_date: "1800000000"`, `max_connections: "1"`, `allowed_output_formats: ["m3u8","ts"]`, et `server_info` minimal.
- `&action=get_live_categories` : 40 catégories, `category_id` en chaîne `"1"`…`"40"`, noms `Sport`, `Infos`, `Cinéma`, `Enfants`… ; la 39 s'appelle `XXX Adult`.
- `&action=get_live_streams` : `--channels` flux répartis sur les catégories ; variations volontaires : `num` en entier sauf un sur trois en chaîne, `stream_icon` vide un sur cinq, `is_adult` absent un sur sept, `is_adult: "1"` pour la catégorie 39, le flux 1 a `category_id: "9999"` (catégorie inexistante), le flux 2 n'a pas de `num`. Un nom sur dix porte un accent (`Café TV`).
- `&action=get_short_epg&stream_id=N&limit=2` : deux `epg_listings` avec `title` et `description` en base64 (« Programme N en cours », « Programme N suivant »), `start_timestamp` = maintenant − 1200 s, `stop_timestamp` = maintenant + 2400 s, puis le suivant, en chaînes.
- `GET /live/test/test/{id}.ts` : `Content-Type: video/mp2t`, envoi en boucle du contenu de `media/test.ts` par morceaux de 64 Ko avec une pause de 20 ms (shortcut : les compteurs de continuité sautent à chaque boucle, suffisant pour tester la reconnexion ; à remplacer par un vrai mux en direct si la qualité d'image du test devient un sujet).
- `GET /live/test/test/{id}.m3u8` : contenu de `media/hls/index.m3u8` dont les segments sont réécrits en `hls/segN.ts` ; `GET /live/test/test/hls/{seg}` : le segment.
- `GET /get.php?username&password&type=m3u_plus&output=ts` : M3U des mêmes flux, fins de ligne `\r\n`, `#EXTINF:-1 tvg-id="…" tvg-logo="…" group-title="…",Nom`.
- `GET /cut` : passe en mode coupé, les routes de flux répondent `503` et ferment ; `GET /restore` : rétablit ; `GET /status` : `{"cut": false}`.
- Tout identifiant inconnu dans l'URL de flux → `404`.

- [ ] **Étape 3 : vérifier avec curl**

```bash
python3 tools/fake-xtream/server.py --channels 100 & sleep 1
curl -s 'http://127.0.0.1:8080/player_api.php?username=test&password=test' | python3 -c 'import sys,json; assert json.load(sys.stdin)["user_info"]["auth"]==1; print("login ok")'
curl -s 'http://127.0.0.1:8080/player_api.php?username=test&password=test&action=get_live_streams' | python3 -c 'import sys,json; assert len(json.load(sys.stdin))==100; print("streams ok")'
curl -s -o /dev/null -w '%{http_code} %{content_type}\n' --max-time 2 'http://127.0.0.1:8080/live/test/test/5.ts'
curl -s 'http://127.0.0.1:8080/cut' && curl -s -o /dev/null -w '%{http_code}\n' 'http://127.0.0.1:8080/live/test/test/5.ts'
curl -s 'http://127.0.0.1:8080/restore'; kill %1
```

Attendu : `login ok`, `streams ok`, `200 video/mp2t` (ou code `000` sur dépassement du délai avec le type `video/mp2t`), puis `503`.

- [ ] **Étape 4 : README et commit**

`tools/fake-xtream/README.md` : les trois commandes (médias, serveur, cut/restore) et l'adresse vue de l'émulateur. Commit : `chore(ipz): add fake Xtream server and test media`.

---

### Task 2: modèles et client Xtream (URL, analyse tolérante)

**Fichiers :**
- Créer : `data/model/Models.kt`, `data/xtream/XtreamApi.kt`
- Test : `XtreamUrlsTest.kt`, `XtreamParseTest.kt`

**Interfaces :**
- Produit :

```kotlin
@Serializable data class Channel(val id: String, val number: Int, val name: String, val logo: String? = null, val categoryId: String, val epgId: String? = null, val adult: Boolean = false, val url: String? = null)
@Serializable data class Category(val id: String, val name: String, val adult: Boolean = false)
@Serializable sealed class Account {
  @Serializable @SerialName("xtream") data class Xtream(val server: String, val username: String, val password: String, val allowedFormats: List<String>, val expiresAt: Long?, val status: String, val maxConnections: Int?) : Account()
  @Serializable @SerialName("m3u") data class M3u(val url: String) : Account()
}
data class Program(val title: String, val start: Long, val end: Long)          // secondes epoch
data class NowNext(val now: Program?, val next: Program?)
data class Playlist(val categories: List<Category>, val channels: List<Channel>)
enum class StreamFormat { AUTO, HLS, TS }
const val CAT_FAVORITES = "fav"; const val CAT_ALL = "all"

fun normalizeServerUrl(input: String): String                 // "scheme://host[:port]" seulement
class XtreamUrls(val server: String, val username: String, val password: String) {
  fun playerApi(action: String? = null, params: Map<String, String> = emptyMap()): String
  fun live(streamId: String, ext: String): String
}
val XtreamJson: Json                                           // ignoreUnknownKeys, isLenient, coerceInputValues, explicitNulls = false
data class LoginInfo(val auth: Boolean, val status: String, val expiresAt: Long?, val allowedFormats: List<String>, val maxConnections: Int?)
fun parseLogin(body: String): LoginInfo
fun parseCategories(body: String): List<Category>
fun parseStreams(body: String, adultCategoryIds: Set<String>): List<Channel>
fun isAdultName(name: String): Boolean
class XtreamClient(private val http: OkHttpClient, private val urls: XtreamUrls) {
  suspend fun login(): LoginInfo
  suspend fun fetchPlaylist(): Playlist                        // catégories puis flux
  suspend fun shortEpgBody(streamId: String): String           // analysé en tâche 5
}
```

- [ ] **Étape 1 : tests d'URL**

```kotlin
class XtreamUrlsTest {
  @Test fun addsSchemeAndKeepsPort() = assertEquals("http://exemple.com:8080", normalizeServerUrl("exemple.com:8080"))
  @Test fun stripsTrailingSlashAndPath() {
    assertEquals("http://exemple.com:8080", normalizeServerUrl("http://exemple.com:8080/"))
    assertEquals("https://tv.exemple.com", normalizeServerUrl(" https://tv.exemple.com/player_api.php "))
    assertEquals("http://exemple.com:8080", normalizeServerUrl("http://exemple.com:8080/get.php?username=a&password=b"))
  }
  @Test fun playerApiEncodesCredentials() {
    val u = XtreamUrls("http://s", "user", "p@ss w")
    assertEquals("http://s/player_api.php?username=user&password=p%40ss+w", u.playerApi())
    assertEquals("http://s/player_api.php?username=user&password=p%40ss+w&action=get_short_epg&stream_id=5&limit=2",
      u.playerApi("get_short_epg", mapOf("stream_id" to "5", "limit" to "2")))
  }
  @Test fun liveUrl() = assertEquals("http://s/live/user/pass/12.ts", XtreamUrls("http://s", "user", "pass").live("12", "ts"))
}
```

- [ ] **Étape 2 : lancer, constater l'échec**

Run : `./gradlew testDebugUnitTest --tests '*XtreamUrlsTest*'`. Attendu : échec de compilation (symboles absents).

- [ ] **Étape 3 : écrire `Models.kt` et la partie URL de `XtreamApi.kt`**

`normalizeServerUrl` : trim ; préfixe `http://` si pas de `://` ; `java.net.URI` ; reconstruit `scheme://host` plus `:port` si `port != -1`. `playerApi` : `URLEncoder.encode(x, "UTF-8")` pour user, pass et chaque paramètre, `action` ajouté avant les `params`. `live` : encode user et pass de la même façon.

- [ ] **Étape 4 : lancer, constater le succès**

Run : même commande. Attendu : PASS.

- [ ] **Étape 5 : tests d'analyse**

```kotlin
class XtreamParseTest {
  private val login = """{"user_info":{"auth":1,"status":"Active","exp_date":"1710000000","max_connections":"1","allowed_output_formats":["m3u8","ts"]},"server_info":{"url":"s"}}"""
  @Test fun parsesActiveLogin() {
    val l = parseLogin(login)
    assertTrue(l.auth); assertEquals("Active", l.status); assertEquals(1710000000L, l.expiresAt)
    assertEquals(listOf("m3u8", "ts"), l.allowedFormats); assertEquals(1, l.maxConnections)
  }
  @Test fun authAsStringAndNullExpiry() {
    val l = parseLogin("""{"user_info":{"auth":"1","status":"Active","exp_date":null,"allowed_output_formats":["ts"]}}""")
    assertTrue(l.auth); assertNull(l.expiresAt)
  }
  @Test fun refusedLogin() = assertFalse(parseLogin("""{"user_info":{"auth":0}}""").auth)
  @Test fun categoriesWithAdultFlag() {
    val c = parseCategories("""[{"category_id":"1","category_name":"Sport","parent_id":0},{"category_id":"39","category_name":"XXX Adult","parent_id":0}]""")
    assertEquals(listOf("1", "39"), c.map { it.id }); assertFalse(c[0].adult); assertTrue(c[1].adult)
  }
  @Test fun streamsTolerateMessyFields() {
    val body = """[
      {"num":12,"name":"Canal Sport 1","stream_id":101,"stream_icon":"http://l/1.png","category_id":"1","is_adult":"0"},
      {"num":"13","name":" Café TV ","stream_id":"102","stream_icon":"","category_id":"9999"},
      {"name":"Sans numéro","stream_id":103,"category_id":"39","is_adult":"1"},
      {"name":"Sans id","category_id":"1"}]"""
    val s = parseStreams(body, adultCategoryIds = setOf("39"))
    assertEquals(3, s.size)
    assertEquals(listOf(12, 13, 3), s.map { it.number })
    assertEquals("Café TV", s[1].name); assertNull(s[1].logo); assertEquals("9999", s[1].categoryId)
    assertEquals("101", s[0].id); assertFalse(s[0].adult); assertTrue(s[2].adult)
  }
  @Test fun adultNames() {
    assertTrue(isAdultName("Films XXX")); assertTrue(isAdultName("18+ Cinéma")); assertTrue(isAdultName("ADULT"))
    assertFalse(isAdultName("Sport")); assertFalse(isAdultName("Enfants"))
  }
}
```

- [ ] **Étape 6 : lancer, constater l'échec**

Run : `./gradlew testDebugUnitTest --tests '*XtreamParseTest*'`. Attendu : FAIL.

- [ ] **Étape 7 : écrire les DTO, `XtreamJson`, les `parse*`, `XtreamClient`**

DTO privés `@Serializable` avec tous les champs en `String? = null` (`num`, `stream_id`, `category_id`, `is_adult`, `auth`, `max_connections`, `exp_date`…) : avec `isLenient`, un nombre JSON se lit comme chaîne ; si un test montre le contraire, typer ces champs `JsonPrimitive?` et lire `.content`. Règles de correspondance : `number = num?.toIntOrNull() ?: (index + 1)` ; `name = trim()`, vide → `"Chaîne $id"` ; sans `stream_id` → ignoré ; `logo = stream_icon?.takeIf { it.isNotBlank() }` ; `adult = is_adult == "1" || categoryId in adultCategoryIds` ; `expiresAt = exp_date?.toLongOrNull()` ; `auth` vrai si `"1"`. `isAdultName` : le nom en minuscules contient `adult`, `xxx` ou `18+`. `XtreamClient` : `OkHttpClient` fourni (délais 10 s / 20 s posés par `AppGraph`), appels dans `Dispatchers.IO`, corps non-2xx → `IOException("HTTP $code")`. `fetchPlaylist` décode en flux (`Json.decodeFromStream` sur `body.byteStream()`) par des surcharges internes prenant un `InputStream`, pour ne pas tenir 30 000 chaînes deux fois en mémoire ; les signatures `String` restent pour les tests.

- [ ] **Étape 8 : lancer, constater le succès, commit**

Run : `./gradlew testDebugUnitTest`. Attendu : tous PASS. Commit : `feat(ipz): add Xtream client with tolerant parsing`.

---

### Task 3: lecteur de M3U

**Fichiers :**
- Créer : `data/m3u/M3uParser.kt`
- Test : `M3uParserTest.kt`

**Interfaces :**
- Consomme : `Channel`, `Category`, `Playlist`, `isAdultName` (tâche 2).
- Produit : `object M3uParser { fun parse(text: String): Playlist }` ; lève `IllegalArgumentException` si le texte ne commence pas par `#EXTM3U` (BOM retiré).

- [ ] **Étape 1 : tests**

```kotlin
class M3uParserTest {
  private val m3u = "﻿#EXTM3U\r\n" +
    "#EXTINF:-1 tvg-id=\"cs1.fr\" tvg-logo=\"http://l/cs1.png\" group-title=\"Sport\" tvg-chno=\"124\",Canal Sport 1\r\n" +
    "http://s/live/u/p/101.ts\r\n" +
    "#EXTINF:-1 group-title=\"Infos\",Info 24, la chaîne\r\n" +
    "http://s/live/u/p/102.ts\r\n" +
    "#EXTINF:-1,Nom simple\r\n" +
    "\r\n" +
    "http://s/live/u/p/103.ts\r\n" +
    "#EXTINF:-1 group-title=\"XXX\",Interdit\r\n" +
    "http://s/live/u/p/104.ts\r\n"
  @Test fun parsesChannelsAndCategories() {
    val p = M3uParser.parse(m3u)
    assertEquals(4, p.channels.size)
    assertEquals(Channel(id = "http://s/live/u/p/101.ts", number = 124, name = "Canal Sport 1", logo = "http://l/cs1.png",
      categoryId = "Sport", epgId = "cs1.fr", url = "http://s/live/u/p/101.ts"), p.channels[0])
    assertEquals("Info 24, la chaîne", p.channels[1].name); assertEquals(2, p.channels[1].number)
    assertEquals("Autres", p.channels[2].categoryId); assertNull(p.channels[2].logo)
    assertTrue(p.channels[3].adult)
    assertEquals(listOf("Sport", "Infos", "Autres", "XXX"), p.categories.map { it.id })
    assertTrue(p.categories[3].adult)
  }
  @Test fun rejectsNonM3u() { assertThrows(IllegalArgumentException::class.java) { M3uParser.parse("<html>") } }
}
```

- [ ] **Étape 2 : lancer, constater l'échec**

Run : `./gradlew testDebugUnitTest --tests '*M3uParserTest*'`. Attendu : FAIL.

- [ ] **Étape 3 : implémenter `M3uParser.parse`**

Lignes découpées sur `\r?\n`, BOM `﻿` retiré. Attributs : regex `(\S+?)="(.*?)"`. Nom : texte après la dernière `",` s'il y a des attributs, sinon après la première virgule. L'URL est la prochaine ligne non vide ne commençant pas par `#`. `id = url`, `number = tvg-chno` ou l'index courant (1 pour la première), `categoryId = group-title ?: "Autres"`, catégories dans l'ordre d'apparition avec `adult = isAdultName(nom)`, chaîne `adult` si sa catégorie l'est.

- [ ] **Étape 4 : lancer, constater le succès, commit**

Run : `./gradlew testDebugUnitTest`. Attendu : PASS. Commit : `feat(ipz): add M3U playlist parser`.

---

### Task 4: préférences, cache et dépôt de chaînes

**Fichiers :**
- Créer : `data/Prefs.kt`, `data/ChannelCache.kt`, `data/ChannelRepository.kt`, `data/Text.kt`
- Modifier : `AppGraph.kt` (instancie OkHttp 10 s / 20 s, `XtreamJson`, `Prefs`, `ChannelCache(File(filesDir, "channels.json"))`, `ChannelRepository`)
- Test : `ChannelRepositoryTest.kt`

**Interfaces :**
- Consomme : modèles et `Playlist` (tâche 2).
- Produit :

```kotlin
class Prefs(context: Context) {                         // DataStore<Preferences> nommé "ipzappeur"
  val account: Flow<Account?>;        suspend fun setAccount(a: Account?)          // JSON via XtreamJson
  val favorites: Flow<Set<String>>;   suspend fun toggleFavorite(id: String)
  val lastChannelId: Flow<String?>;   suspend fun setLastChannelId(id: String?)
  val streamFormat: Flow<StreamFormat>; suspend fun setStreamFormat(f: StreamFormat)   // défaut AUTO
  val autoReconnect: Flow<Boolean>;   suspend fun setAutoReconnect(b: Boolean)         // défaut true
  val resumeLast: Flow<Boolean>;      suspend fun setResumeLast(b: Boolean)            // défaut true
  suspend fun clearAll()
}
fun interface ChannelSource { suspend fun fetch(): Playlist }
class XtreamChannelSource(client: XtreamClient) : ChannelSource
class M3uChannelSource(http: OkHttpClient, url: String) : ChannelSource      // GET puis M3uParser.parse
@Serializable data class Cached(val savedAt: Long, val categories: List<Category>, val channels: List<Channel>)
class ChannelCache(private val file: File, private val json: Json) { fun read(): Cached?; fun write(c: Cached); fun delete() }
data class Catalog(val savedAt: Long?, val categories: List<Category>, val channels: List<Channel>)   // déjà filtrés des contenus adultes
data class UiCategory(val id: String, val name: String, val count: Int)
class ChannelRepository(private val cache: ChannelCache, private val clock: () -> Long = System::currentTimeMillis) {
  val catalog: StateFlow<Catalog>
  fun loadFromCache()
  suspend fun refresh(source: ChannelSource): Result<Unit>     // échec → catalog inchangé
  fun isStale(): Boolean                                       // savedAt nul ou > 24 h
  fun categoriesForUi(favorites: Set<String>): List<UiCategory>   // Favoris, Toutes, puis celles du fournisseur, avec compte
  fun channelsIn(categoryId: String, favorites: Set<String>): List<Channel>
  fun search(query: String): List<Channel>                     // vide si query vide ; insensible aux accents et à la casse
  fun byNumber(n: Int): Channel?
  fun byId(id: String): Channel?
}
fun String.foldAccents(): String                               // NFD puis suppression des marques, minuscules
```

- [ ] **Étape 1 : tests du dépôt**

```kotlin
class ChannelRepositoryTest {
  private val sport = Category("1", "Sport"); private val adult = Category("39", "XXX", adult = true)
  private val a = Channel("101", 124, "Canal Sport 1", categoryId = "1")
  private val b = Channel("102", 13, "Café TV", categoryId = "9999")
  private val x = Channel("103", 3, "Interdit", categoryId = "39", adult = true)
  private val playlist = Playlist(listOf(sport, adult), listOf(a, b, x))
  private var now = 1_000_000_000_000L
  private fun repo(file: File) = ChannelRepository(ChannelCache(file, XtreamJson)) { now }
  private val tmp get() = File.createTempFile("ch", ".json").also { it.delete() }

  @Test fun refreshStoresFilteredCatalogAndWritesCache() = runTest {
    val f = tmp; val r = repo(f)
    assertTrue(r.refresh { playlist }.isSuccess)
    assertEquals(listOf("101", "102"), r.catalog.value.channels.map { it.id })
    assertEquals(listOf("1"), r.catalog.value.categories.map { it.id })
    assertEquals(now, r.catalog.value.savedAt); assertTrue(f.exists())
    val again = repo(f); again.loadFromCache(); assertEquals(2, again.catalog.value.channels.size)
  }
  @Test fun failedRefreshKeepsPreviousCatalog() = runTest {
    val r = repo(tmp); r.refresh { playlist }
    val res = r.refresh { throw IOException("down") }
    assertTrue(res.isFailure); assertEquals(2, r.catalog.value.channels.size)
  }
  @Test fun categoriesAndMembership() = runTest {
    val r = repo(tmp); r.refresh { playlist }
    val cats = r.categoriesForUi(favorites = setOf("102"))
    assertEquals(listOf(CAT_FAVORITES, CAT_ALL, "1"), cats.map { it.id })
    assertEquals(listOf(1, 2, 1), cats.map { it.count })
    assertEquals(listOf("102"), r.channelsIn(CAT_FAVORITES, setOf("102")).map { it.id })
    assertEquals(listOf("101", "102"), r.channelsIn(CAT_ALL, emptySet()).map { it.id })
    assertEquals(listOf("101"), r.channelsIn("1", emptySet()).map { it.id })
  }
  @Test fun searchIgnoresAccentsAndCase() = runTest {
    val r = repo(tmp); r.refresh { playlist }
    assertEquals(listOf("102"), r.search("CAFE").map { it.id }); assertTrue(r.search("").isEmpty())
  }
  @Test fun staleness() = runTest {
    val r = repo(tmp); assertTrue(r.isStale())
    r.refresh { playlist }; assertFalse(r.isStale())
    now += 25 * 3600_000L; assertTrue(r.isStale())
  }
  @Test fun lookups() = runTest {
    val r = repo(tmp); r.refresh { playlist }
    assertEquals("101", r.byNumber(124)?.id); assertNull(r.byNumber(999_999)); assertEquals("102", r.byId("102")?.id)
  }
}
```

- [ ] **Étape 2 : lancer, constater l'échec**

Run : `./gradlew testDebugUnitTest --tests '*ChannelRepositoryTest*'`. Attendu : FAIL.

- [ ] **Étape 3 : implémenter `Text.kt`, `ChannelCache`, `ChannelRepository`, `Prefs`, les deux `ChannelSource`**

Le filtrage adulte se fait dans `refresh` : chaînes `adult` et catégories `adult` retirées avant d'écrire le cache. `channelsIn` trie par `number`. Les chaînes dont la catégorie n'existe pas restent dans `Toutes` sans catégorie ajoutée. `search` compare `name.foldAccents()` avec `query.foldAccents()` en `contains`. `Prefs` : clés `account`, `favorites` (stringSet), `last_channel`, `stream_format`, `auto_reconnect`, `resume_last`. `AppGraph` expose `prefs`, `repo`, `http`, et `fun xtreamClient(account: Account.Xtream): XtreamClient`.

- [ ] **Étape 4 : lancer, constater le succès, commit**

Run : `./gradlew testDebugUnitTest`. Attendu : PASS. Commit : `feat(ipz): add channel repository with cache, favorites and search`.

---

### Task 5: programme en cours et suivant (EPG court)

**Fichiers :**
- Créer : `data/epg/Epg.kt`
- Test : `EpgTest.kt`

**Interfaces :**
- Consomme : `Program`, `NowNext`, `XtreamJson`, `XtreamClient.shortEpgBody`.
- Produit :

```kotlin
fun decodeB64(s: String): String                                   // retourne s tel quel si le base64 est invalide
fun parseShortEpg(body: String, nowSec: Long): NowNext              // now = listing couvrant nowSec sinon le premier ; next = le suivant
class EpgCache(private val fetch: suspend (streamId: String) -> NowNext, private val clock: () -> Long) {
  suspend fun get(streamId: String): NowNext                        // TTL 10 min par chaîne ; en cas d'exception, NowNext(null, null) sans mise en cache
}
```

- [ ] **Étape 1 : tests**

```kotlin
class EpgTest {
  private val body = """{"epg_listings":[
    {"title":"TGlndWUgZGVzIGNoYW1waW9ucw==","start_timestamp":"1000","stop_timestamp":"2000"},
    {"title":"!!!pas-du-base64","start_timestamp":"2000","stop_timestamp":"3000"}]}"""
  @Test fun decodesTitlesAndPicksNowNext() {
    val nn = parseShortEpg(body, nowSec = 1500)
    assertEquals(Program("Ligue des champions", 1000, 2000), nn.now)
    assertEquals("!!!pas-du-base64", nn.next?.title)
  }
  @Test fun emptyListings() = assertEquals(NowNext(null, null), parseShortEpg("""{"epg_listings":[]}""", 0))
  @Test fun cacheHonoursTtl() = runTest {
    var calls = 0; var now = 0L
    val c = EpgCache({ calls++; NowNext(null, null) }) { now }
    c.get("1"); c.get("1"); assertEquals(1, calls)
    now += 10 * 60_000L + 1; c.get("1"); assertEquals(2, calls)
  }
}
```

- [ ] **Étape 2 : lancer, constater l'échec ; Étape 3 : implémenter ; Étape 4 : lancer, constater le succès**

Run : `./gradlew testDebugUnitTest --tests '*EpgTest*'` avant et après. `decodeB64` : `java.util.Base64.getDecoder()` dans un `runCatching`, résultat en UTF-8. `AppGraph` expose `fun epgCache(client: XtreamClient): EpgCache` dont `fetch` appelle `parseShortEpg(client.shortEpgBody(id), clock()/1000)`.

- [ ] **Étape 5 : commit**

`feat(ipz): add short EPG parsing and cache`.

---

### Task 6: politique de reconnexion et saisie de numéro

**Fichiers :**
- Créer : `player/ReconnectPolicy.kt`, `player/NumberEntry.kt`
- Test : `ReconnectPolicyTest.kt`, `NumberEntryTest.kt`

**Interfaces :**
- Produit :

```kotlin
class ReconnectPolicy(val delaysMs: List<Long> = listOf(1_000, 2_000, 4_000, 8_000, 16_000)) {
  val maxAttempts: Int get() = delaysMs.size
  fun delayFor(attempt: Int): Long?        // attempt 1..maxAttempts, sinon null
}
class NumberEntry(private val maxDigits: Int = 5) {
  val digits: String
  fun press(digit: Int): String            // ignore au-delà de maxDigits, renvoie digits
  fun value(): Int?                         // null si vide
  fun clear()
}
```

- [ ] **Étape 1 : tests**

```kotlin
class ReconnectPolicyTest {
  @Test fun delaysAndExhaustion() { val p = ReconnectPolicy()
    assertEquals(1_000L, p.delayFor(1)); assertEquals(16_000L, p.delayFor(5)); assertNull(p.delayFor(6)); assertEquals(5, p.maxAttempts) }
}
class NumberEntryTest {
  @Test fun buildsNumberAndCaps() { val n = NumberEntry()
    assertNull(n.value()); n.press(1); n.press(2); assertEquals("124", n.press(4)); assertEquals(124, n.value())
    n.press(5); n.press(6); assertEquals("12456", n.press(7)); n.clear(); assertNull(n.value()) }
}
```

- [ ] **Étape 2 : échec, implémentation, succès, commit**

Run : `./gradlew testDebugUnitTest`. Commit : `feat(ipz): add reconnect policy and channel number entry`.

---

### Task 7: résolution des URL de flux et contrôleur du lecteur

**Fichiers :**
- Créer : `player/StreamUrlResolver.kt`, `player/ConnectivityWatcher.kt`, `player/PlayerController.kt`
- Modifier : `AppGraph.kt` (expose `connectivity`, `player: PlayerController`)
- Test : `StreamUrlResolverTest.kt`

**Interfaces :**
- Consomme : `ReconnectPolicy`, `Account`, `Channel`, `StreamFormat`, `XtreamUrls`.
- Produit :

```kotlin
object StreamUrlResolver {
  fun extsToTry(account: Account.Xtream, setting: StreamFormat): List<String>
  fun url(account: Account, channel: Channel, ext: String): String      // M3u → channel.url!!
}
class ConnectivityWatcher(context: Context) { val online: StateFlow<Boolean>; suspend fun awaitOnline() }
sealed interface PlaybackState {
  data object Idle : PlaybackState
  data class Playing(val channel: Channel) : PlaybackState
  data class Reconnecting(val channel: Channel, val attempt: Int, val maxAttempts: Int, val nextInSec: Int) : PlaybackState
  data class Failed(val channel: Channel) : PlaybackState
}
class PlayerController(context: Context, private val policy: ReconnectPolicy, private val connectivity: ConnectivityWatcher, private val scope: CoroutineScope) {
  val player: ExoPlayer
  val state: StateFlow<PlaybackState>
  val restored: SharedFlow<Unit>          // émis quand une reconnexion réussit
  val firstFrameMs: SharedFlow<Long>      // délai entre play() et la première image, pour les mesures
  var autoReconnect: Boolean
  fun play(account: Account, channel: Channel, format: StreamFormat)
  fun retryNow(); fun stop(); fun release()
}
```

- [ ] **Étape 1 : tests du résolveur**

```kotlin
class StreamUrlResolverTest {
  private val acc = Account.Xtream("http://s", "u", "p", allowedFormats = listOf("m3u8", "ts"), expiresAt = null, status = "Active", maxConnections = 1)
  private val ch = Channel("12", 1, "C", categoryId = "1")
  @Test fun autoPrefersTsWhenAllowed() = assertEquals(listOf("ts", "m3u8"), StreamUrlResolver.extsToTry(acc, StreamFormat.AUTO))
  @Test fun autoFallsBackToHlsWhenTsNotAllowed() = assertEquals(listOf("m3u8", "ts"), StreamUrlResolver.extsToTry(acc.copy(allowedFormats = listOf("m3u8")), StreamFormat.AUTO))
  @Test fun forcedFormats() { assertEquals(listOf("m3u8"), StreamUrlResolver.extsToTry(acc, StreamFormat.HLS)); assertEquals(listOf("ts"), StreamUrlResolver.extsToTry(acc, StreamFormat.TS)) }
  @Test fun urls() {
    assertEquals("http://s/live/u/p/12.ts", StreamUrlResolver.url(acc, ch, "ts"))
    assertEquals("http://x/y.ts", StreamUrlResolver.url(Account.M3u("http://x/list.m3u"), ch.copy(url = "http://x/y.ts"), "ts"))
  }
}
```

- [ ] **Étape 2 : échec, puis implémentation du résolveur, puis succès**

Run : `./gradlew testDebugUnitTest --tests '*StreamUrlResolverTest*'`.

- [ ] **Étape 3 : implémenter `ConnectivityWatcher` et `PlayerController`**

`ConnectivityWatcher` : `ConnectivityManager.registerDefaultNetworkCallback` (API 24+) sinon `NetworkCallback` avec `NetworkRequest` ; `online` vrai si un réseau avec `NET_CAPABILITY_INTERNET` est disponible.

`PlayerController` : `ExoPlayer.Builder(context).setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(5_000, 30_000, 1_500, 3_000).setBackBuffer(0, false).build())`, `setHandleAudioBecomingNoisy(false)`, `setWakeMode(C.WAKE_MODE_NETWORK)`. `play` : `stop()` du flux courant, mémorise `exts = extsToTry`, index 0, `attempt = 0`, `setMediaItem(MediaItem.fromUri(url))`, `prepare()`, `playWhenReady = true`, état `Playing`. Écouteur : `onPlayerError` ou `STATE_BUFFERING` qui dure plus de 10 s → `onInterrupted()` ; `onPlaybackStateChanged(STATE_READY)` → si on était en reconnexion, état `Playing` et `restored.emit(Unit)` ; `onRenderedFirstFrame` → `firstFrameMs.emit(now - playStartedAt)`. `onInterrupted()` : s'il reste une extension non essayée dans `exts` → passer à la suivante et relancer sans compter ; sinon si `!autoReconnect` → `Failed` ; sinon `attempt++`, `policy.delayFor(attempt)` nul → `Failed`, sinon état `Reconnecting` avec compte à rebours d'une seconde en seconde, puis si `!connectivity.online.value` → `awaitOnline()` et relance immédiate, sinon relance après le délai. `retryNow()` : `attempt = 0`, relance immédiate. `stop()` : `player.stop()` + `clearMediaItems()`, état `Idle`, annule les travaux de reconnexion. `release()` : `player.release()`.

- [ ] **Étape 4 : build et commit**

Run : `./gradlew assembleDebug testDebugUnitTest`. Attendu : BUILD SUCCESSFUL. Commit : `feat(ipz): add single ExoPlayer controller with reconnection`.

---

### Task 8: thème, navigation et écran de connexion

**Fichiers :**
- Créer : `ui/AppNav.kt`, `ui/AppViewModel.kt`, `ui/login/LoginScreen.kt`, `ui/login/LoginViewModel.kt`, `ui/common/Focus.kt`, `ui/common/KeyHints.kt`
- Modifier : `MainActivity.kt`, `res/values/strings.xml`

**Interfaces :**
- Consomme : `Prefs`, `ChannelRepository`, `XtreamClient`, `M3uChannelSource`, `normalizeServerUrl`.
- Produit :

```kotlin
sealed interface Screen { data object Loading : Screen; data object Login : Screen; data object Player : Screen; data object Settings : Screen }
class AppViewModel(graph: AppGraph) : ViewModel() { val screen: StateFlow<Screen>; fun go(s: Screen); fun start() }   // start : compte présent → Player, sinon Login
class LoginViewModel(graph: AppGraph) : ViewModel() {
  enum class Tab { XTREAM, M3U }
  data class Ui(val tab: Tab = Tab.XTREAM, val server: String = "", val user: String = "", val pass: String = "", val m3uUrl: String = "", val showPass: Boolean = false, val busy: Boolean = false, val error: String? = null)
  val ui: StateFlow<Ui>; fun update(f: (Ui) -> Ui); fun connect(onDone: () -> Unit)
}
fun Modifier.tvFocusRing(): Modifier       // anneau #F2F4F7 2 dp + fond #1E2733 quand focalisé, via onFocusChanged
@Composable fun KeyHints(vararg hints: Pair<String, String>)   // touche, action ; style de la maquette
```

- [ ] **Étape 1 : textes**

`strings.xml`, copie exacte : `login_title` = « Connectez votre abonnement IPTV » ; `login_subtitle` = « Entrez les informations données par votre fournisseur. Vous ne le ferez qu'une fois. » ; `tab_xtream` = « Identifiants Xtream » ; `tab_m3u` = « Lien M3U » ; `field_server` = « Adresse du serveur » ; `field_user` = « Nom d'utilisateur » ; `field_pass` = « Mot de passe » ; `field_m3u` = « Lien de la playlist M3U » ; `show` = « Afficher » ; `hide` = « Masquer » ; `connect` = « Se connecter » ; `connecting` = « Connexion… » ; `err_unreachable` = « Serveur injoignable. Vérifiez l'adresse et la connexion internet de la télé. » ; `err_auth` = « Identifiants refusés par le fournisseur. » ; `err_expired` = « Abonnement expiré ou désactivé chez le fournisseur. » ; `err_m3u` = « Lien M3U illisible. » ; `hint_move` = « Se déplacer » ; `hint_ok` = « Valider » ; `hint_back` = « Quitter ».

- [ ] **Étape 2 : écrire `LoginViewModel.connect`**

Xtream : `normalizeServerUrl(server)` ; `client.login()` ; `!auth` → `err_auth` ; `status != "Active"` → `err_expired` ; `IOException` → `err_unreachable` ; sinon `prefs.setAccount(Account.Xtream(…))`, `repo.refresh(XtreamChannelSource(client))` (échec → `err_unreachable`, compte non enregistré), `onDone()`. M3U : `M3uChannelSource(http, url)` ; `IllegalArgumentException` → `err_m3u` ; `IOException` → `err_unreachable` ; succès → `prefs.setAccount(Account.M3u(url))`, `onDone()`. Les champs saisis restent après une erreur.

- [ ] **Étape 3 : écrire `LoginScreen`, `AppNav`, `MainActivity`**

Mise en page de la maquette (écran 1) en dp = px ÷ 2 : colonne centrée de 460 dp, titre 26 sp, sous-titre 14 sp, onglets dans un conteneur `#151B23`, champs `BasicTextField` de 48 dp de haut sur fond `#151B23`, bouton `androidx.tv.material3.Button` de 48 dp plein `#FFB020` texte `#0B0F14` 16 sp, aide en bas avec `KeyHints`. Premier champ focalisé à l'ouverture (`FocusRequester` + `LaunchedEffect`). Champ mot de passe avec `PasswordVisualTransformation` sauf si `showPass`. `AppNav` : `when (screen)` → `LoginScreen`, `PlayerScreen` (tâche 9, placeholder `Text` pour l'instant), `SettingsScreen` (tâche 12, placeholder). `MainActivity` : `setContent { IpzTheme { AppNav(graph) } }`, `window.addFlags(FLAG_KEEP_SCREEN_ON)`.

- [ ] **Étape 4 : créer l'émulateur Android TV à 1 Go et vérifier à la main**

```bash
SDK=/opt/homebrew/share/android-commandlinetools
yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" "system-images;android-36;android-tv;arm64-v8a"
echo no | "$SDK/cmdline-tools/latest/bin/avdmanager" create avd -n ipz_tv -k "system-images;android-36;android-tv;arm64-v8a" -d tv_1080p
sed -i '' 's/^hw.ramSize=.*/hw.ramSize=1024/' ~/.android/avd/ipz_tv.avd/config.ini; grep -q '^hw.ramSize' ~/.android/avd/ipz_tv.avd/config.ini || echo 'hw.ramSize=1024' >> ~/.android/avd/ipz_tv.avd/config.ini
"$SDK/emulator/emulator" -avd ipz_tv -no-snapshot -netdelay none -netspeed full &
python3 tools/fake-xtream/server.py --channels 30000 &
./gradlew installDebug && adb shell am start -n io.github.vladnacht.ipzappeur/.MainActivity
```

Vérifications (saisie par `adb shell input text` et `adb shell input keyevent`) : serveur `10.0.2.2:8080` + `test`/`test` → passe à l'écran Player (placeholder) et `adb shell run-as io.github.vladnacht.ipzappeur ls files` montre `channels.json` ; mot de passe `faux` → message `err_auth` et champs conservés ; port `8081` → `err_unreachable` ; onglet M3U avec `http://10.0.2.2:8080/get.php?username=test&password=test&type=m3u_plus&output=ts` → passe. Capture : `adb exec-out screencap -p > /tmp/login.png` et regarder que l'écran ressemble à la maquette.

- [ ] **Étape 5 : commit**

`feat(ipz): add login screen for Xtream and M3U accounts`.

---

### Task 9: lecture plein écran, barre d'infos, touches

**Fichiers :**
- Créer : `ui/player/PlayerScreen.kt`, `ui/player/PlayerViewModel.kt`, `ui/player/InfoBar.kt`, `ui/player/ExitConfirm.kt`, `ui/player/NumberOverlay.kt`, `ui/common/LogoTile.kt`
- Modifier : `MainActivity.kt` (touches), `AppNav.kt`, `strings.xml`

**Interfaces :**
- Consomme : `PlayerController`, `ChannelRepository`, `Prefs`, `EpgCache`, `NumberEntry`.
- Produit :

```kotlin
enum class Overlay { None, ChannelList, ExitConfirm }
data class PlayerUi(val channel: Channel? = null, val zapList: List<Channel> = emptyList(), val playback: PlaybackState = PlaybackState.Idle,
  val overlay: Overlay = Overlay.None, val infoBar: Boolean = false, val pendingDigits: String? = null,
  val nowNext: NowNext? = null, val isFavorite: Boolean = false, val toast: String? = null)
class PlayerViewModel(graph: AppGraph) : ViewModel() {
  val ui: StateFlow<PlayerUi>
  fun start()                                  // reprend la dernière chaîne si resumeLast et trouvée, sinon ouvre la liste
  fun tune(channel: Channel, fromList: List<Channel>)
  fun zap(delta: Int)                          // dans zapList, circulaire
  fun pressDigit(d: Int)                       // commit 2 s après le dernier chiffre ; absent → toast « Aucune chaîne numéro N »
  fun toggleFavorite()                         // sur la chaîne en cours ; toast « Ajouté aux favoris » / « Retiré des favoris »
  fun showInfoBar(); fun hideInfoBar(); fun openList(); fun closeOverlay(); fun askExit()
  fun onBackground(); fun onForeground()
  fun handleKey(keyCode: Int, longPress: Boolean): Boolean    // seulement quand overlay == None
}
@Composable fun LogoTile(logo: String?, name: String, size: Dp)   // Coil SubcomposeAsyncImage ; erreur ou null → tuile colorée avec initiales
```

- [ ] **Étape 1 : textes**

`strings.xml` : `exit_title` = « Quitter IPZappeur ? » ; `exit_yes` = « Quitter » ; `exit_no` = « Rester » ; `no_channel_number` = « Aucune chaîne numéro %1$d » ; `fav_added` = « Ajouté aux favoris » ; `fav_removed` = « Retiré des favoris » ; `up_next` = « À suivre à %1$s · %2$s » ; `hint_list` = « Liste des chaînes » ; `hint_zap` = « Zapper » ; `hint_fav` = « Favori » ; `hint_hide` = « Masquer la barre » ; `key_ok` = « OK » ; `key_ok_long` = « OK long » ; `key_back` = « Retour » ; `key_updown` = « ▲ ▼ ».

- [ ] **Étape 2 : touches dans `MainActivity`**

`onKeyDown` : si l'écran est `Player` et `overlay == None` : `KEYCODE_DPAD_CENTER` → `event.startTracking()`, retourne `true` ; autres codes → `vm.handleKey(keyCode, longPress = false)`. `onKeyLongPress(DPAD_CENTER)` → `vm.handleKey(DPAD_CENTER, true)`, mémorise `centerLongHandled = true`. `onKeyUp(DPAD_CENTER)` → si `!centerLongHandled` → `vm.handleKey(DPAD_CENTER, false)` ; remet le drapeau à faux. Sinon, comportement par défaut (Compose gère le focus des panneaux ; chaque panneau ferme sur `BackHandler`).

Table de `handleKey` : `DPAD_UP` et `CHANNEL_DOWN` → `zap(-1)` ; `DPAD_DOWN` et `CHANNEL_UP` → `zap(+1)` ; `DPAD_LEFT`, `DPAD_RIGHT`, `MENU` → `openList()` ; `DPAD_CENTER` court → chiffres en attente ? valider le numéro tout de suite ; sinon barre visible ? `openList()` : `showInfoBar()` ; `DPAD_CENTER` long et `PROG_YELLOW` → `toggleFavorite()` ; `INFO` → bascule la barre ; `0`…`9` → `pressDigit` ; `BACK` → barre visible ? `hideInfoBar()` : `askExit()` ; `MEDIA_PLAY_PAUSE` et `MEDIA_PLAY` → consommés sans effet.

- [ ] **Étape 3 : `PlayerViewModel`**

`tune` : `prefs.setLastChannelId`, `controller.play(account, channel, prefs.streamFormat)`, `showInfoBar()`, `nowNext` via `epgCache.get` (Xtream seulement). `start()` : `repo.loadFromCache()` ; si `repo.isStale()` → `refresh` en arrière-plan, silencieux en cas d'échec ; `resumeLast` et `byId(lastChannelId)` trouvé → `tune(ch, channelsIn(CAT_ALL))`, sinon `openList()`. Barre d'infos : `showInfoBar` relance un `Job` de 5 s qui la masque. `pressDigit` : `NumberEntry` + `Job` de 2 s puis `repo.byNumber`. `onBackground` → `controller.stop()` ; `onForeground` → si `channel != null` → relance `controller.play`. `toast` effacé après 2 s. `controller.autoReconnect` suit `prefs.autoReconnect`.

- [ ] **Étape 4 : `PlayerScreen`, `InfoBar`, `NumberOverlay`, `ExitConfirm`, `LogoTile`**

`PlayerScreen` : `Box` plein écran, `AndroidView { PlayerView(it).apply { useController = false; player = controller.player; resizeMode = RESIZE_MODE_FIT } }` (rendu `SurfaceView`, par défaut), puis les calques selon `ui` : `InfoBar` (bas, fond `rgba(11,15,20,0.94)`, mise en page de l'écran 2 ÷ 2 : numéro 40 sp `#FFB020`, `LogoTile` 56 dp, nom 20 sp, étoile si favori, badge qualité uniquement si `player.videoFormat` connu, programme 15 sp, barre de progression 4 dp, « À suivre », heure 20 sp, `KeyHints(OK → liste, ▲▼ → zapper, OK long → favori, Retour → masquer)`), `NumberOverlay` (haut droit, chiffres 40 sp), `ExitConfirm` (carte centrée 440 dp, deux `Button`, focus sur « Rester »), `ChannelListPanel` (tâche 10) et `InterruptionCard` (tâche 11) : placeholders pour l'instant. Toast : `Surface` en bas au centre 2 s. Images : `App` implémente `SingletonImageLoader.Factory` avec un cache mémoire plafonné à 10 % (`MemoryCache.Builder().maxSizePercent(context, 0.10)`) et `OkHttpNetworkFetcherFactory` sur le client partagé ; `LogoTile` demande l'image à la taille de la tuile en pixels.

- [ ] **Étape 5 : vérification manuelle sur l'émulateur**

Depuis la connexion de la tâche 8 : à l'ouverture, la liste (placeholder) s'affiche ; après `tune` d'une chaîne par le placeholder (bouton temporaire « Lire la chaîne 1 ») : la mire ffmpeg joue plein écran ; `adb shell input keyevent KEYCODE_DPAD_DOWN` change de chaîne et affiche la barre 5 s ; `KEYCODE_1 KEYCODE_2 KEYCODE_4` puis 2 s → chaîne 124 ; `KEYCODE_9 KEYCODE_9 KEYCODE_9 KEYCODE_9 KEYCODE_9` → toast « Aucune chaîne numéro 99999 » ; appui long sur OK (`adb shell input keyevent --longpress KEYCODE_DPAD_CENTER`) → toast favori ; `KEYCODE_BACK` → carte « Quitter IPZappeur ? », `BACK` à nouveau → reste ; `KEYCODE_HOME` puis relance → même chaîne reprend. Capture de la barre d'infos : `adb exec-out screencap -p > /tmp/infobar.png`.

- [ ] **Étape 6 : commit**

`feat(ipz): add full-screen player with info bar and remote keys`.

---

### Task 10: panneau de la liste des chaînes

**Fichiers :**
- Créer : `ui/channels/ChannelListPanel.kt`
- Modifier : `PlayerScreen.kt` (remplace le placeholder), `PlayerViewModel.kt`, `strings.xml`

**Interfaces :**
- Consomme : `PlayerViewModel` (`tune`, `toggleFavorite(channel)`, `closeOverlay`), `ChannelRepository`, `EpgCache`, `AppViewModel.go(Screen.Settings)`.
- Produit : `@Composable fun ChannelListPanel(vm: PlayerViewModel, onSettings: () -> Unit)` ; dans le ViewModel : `data class ListUi(val categories: List<UiCategory>, val selectedCategory: String, val channels: List<Channel>, val query: String, val focusedId: String?, val focusedNowNext: NowNext?)`, `val list: StateFlow<ListUi>`, `fun selectCategory(id)`, `fun setQuery(q)`, `fun setFocused(id)`, `fun toggleFavorite(channel: Channel)`.

- [ ] **Étape 1 : textes**

`cat_favorites` = « Favoris » ; `cat_all` = « Toutes » ; `search_placeholder` = « Rechercher une chaîne » ; `settings` = « Paramètres » ; `channels_count` = « %1$d chaînes » ; `watch` = « Regarder » ; `fav_add` = « Ajouter aux favoris » ; `fav_remove` = « Retirer des favoris » ; `hint_columns` = « Catégories, chaînes, infos » ; `hint_close` = « Fermer la liste » ; `key_leftright` = « ◀ ▶ ».

- [ ] **Étape 2 : écrire le panneau**

Calque plein écran `rgba(11,15,20,0.9)` au-dessus de la vidéo qui continue. Trois colonnes (écran 3 ÷ 2) : catégories 180 dp (`BasicTextField` de recherche 36 dp puis `LazyColumn` de `ListItem` 36 dp ; sélectionnée : fond `#1E2733`, texte `#FFB020` ; en bas, « Paramètres » avec icône engrenage en SVG `ImageVector`), chaînes 360 dp (en-tête nom de catégorie 18 sp + compte ; `LazyColumn(key = id)` de `ListItem(selected = focalisée, onClick = tune(ch, channels), onLongClick = toggleFavorite(ch))` avec numéro 15 sp, `LogoTile` 36 dp, nom 15 sp, étoile si favori ; pas de programme sur les lignes), détails (reste : `LogoTile` 160 dp, nom, `focusedNowNext` titre 17 sp, barre de progression, « À suivre », boutons « Regarder » et favori). `KeyHints` en bas. À l'ouverture, focus sur la ligne de la chaîne en cours (`FocusRequester` + `LaunchedEffect`), catégorie = celle d'où vient la chaîne. `snapshotFlow { focusedId }.debounce(300)` → `epgCache.get`. Recherche non vide → la colonne chaînes montre `repo.search(query)` et l'en-tête « Résultats » ; le calcul part 200 ms après la dernière frappe, hors du fil principal. `BackHandler` → recherche non vide ? la vider : `closeOverlay()`. Fermer le panneau et retourner à la vidéo n'arrête jamais la lecture.

- [ ] **Étape 3 : vérification manuelle**

Avec 30 000 chaînes : ouverture du panneau par OK puis OK, défilement par `adb shell input keyevent KEYCODE_DPAD_DOWN` répété 50 fois : pas de blocage ; `adb shell dumpsys gfxinfo io.github.vladnacht.ipzappeur | grep -A3 "Janky"` après 200 descentes : moins de 10 % d'images en retard ; taper `cafe` dans la recherche → `Café TV…` ; catégorie « Favoris » liste celles basculées ; `XXX Adult` absent des catégories ; OK sur une ligne → lecture et panneau fermé ; retirer les placeholders de la tâche 9. Capture `/tmp/list.png`.

- [ ] **Étape 4 : commit**

`feat(ipz): add channel list panel with categories, search and favorites`.

---

### Task 11: carte de coupure et retour du flux

**Fichiers :**
- Créer : `ui/player/InterruptionCard.kt`
- Modifier : `PlayerScreen.kt`, `PlayerViewModel.kt`, `strings.xml`

**Interfaces :**
- Consomme : `PlaybackState.Reconnecting`, `PlaybackState.Failed`, `controller.retryNow()`, `controller.restored`, `openList()`.
- Produit : `@Composable fun InterruptionCard(state: PlaybackState, onRetry: () -> Unit, onChangeChannel: () -> Unit)`.

- [ ] **Étape 1 : textes**

`cut_title` = « Le flux a été interrompu » ; `cut_body_auto` = « Reconnexion automatique en cours. La chaîne reprendra toute seule dès que le serveur répond. » ; `cut_body_failed` = « Impossible de reprendre le flux pour l'instant. » ; `cut_attempt` = « Essai %1$d sur %2$d · nouvel essai dans %3$d s » ; `cut_retry` = « Réessayer maintenant » ; `cut_change` = « Changer de chaîne » ; `cut_footnote` = « Si cela se répète sur toutes les chaînes, le serveur de votre fournisseur est probablement hors ligne. Vérifiez aussi la connexion internet de la télé. » ; `restored` = « Connexion rétablie ».

- [ ] **Étape 2 : écrire la carte et la brancher**

Carte de l'écran 4 ÷ 2 : 460 dp, fond `#151B23`, rayon 14 dp, numéro + nom en haut, icône wifi barré (`ImageVector`) dans un disque `#2A3441`, titre 22 sp, corps 14 sp, cinq points dont `attempt` en `#FFB020`, ligne d'essai, boutons « Réessayer maintenant » (plein, focus par défaut) et « Changer de chaîne » (contour), note 12 sp. Visible quand `playback` est `Reconnecting` ou `Failed` ; la vidéo derrière reste figée (`PlayerView` conserve la dernière image, `keepContentOnPlayerReset = true`). `restored` → toast « Connexion rétablie » 2 s. `onChangeChannel` → `openList()`.

- [ ] **Étape 3 : vérification manuelle**

Lecture en cours puis `curl -s http://127.0.0.1:8080/cut` : la carte apparaît en moins de 12 s, le compteur avance 1, 2, 4, 8, 16 s ; `curl -s http://127.0.0.1:8080/restore` avant la fin : la vidéo reprend, toast « Connexion rétablie » ; même scénario sans `restore` : après le cinquième essai, boutons actifs, « Réessayer maintenant » avec `restore` fait → reprise ; `adb shell cmd connectivity airplane-mode enable` pendant la lecture → carte ; `disable` → reprise immédiate sans attendre le délai . Le cas « reconnexion automatique coupée » se vérifie à la tâche 12. Capture `/tmp/cut.png`.

- [ ] **Étape 4 : commit**

`feat(ipz): add stream interruption card and reconnection feedback`.

---

### Task 12: écran Paramètres

**Fichiers :**
- Créer : `ui/settings/SettingsScreen.kt`, `ui/settings/SettingsViewModel.kt`
- Modifier : `AppNav.kt`, `strings.xml`

**Interfaces :**
- Consomme : `Prefs`, `ChannelRepository`, `ChannelCache.delete`, `AppViewModel.go`, `PlayerController.stop`.
- Produit : `@Composable fun SettingsScreen(vm: SettingsViewModel, onBack: () -> Unit, onLoggedOut: () -> Unit)` ; `SettingsViewModel` : `data class Ui(val account: Account?, val channelCount: Int, val savedAt: Long?, val refreshing: Boolean, val format: StreamFormat, val autoReconnect: Boolean, val resumeLast: Boolean, val version: String)`, `fun refresh()`, `fun setFormat`, `fun setAutoReconnect`, `fun setResumeLast`, `fun logout()`.

- [ ] **Étape 1 : textes**

`settings_title` = « Paramètres » ; sections `sec_account` = « Compte », `sec_playback` = « Lecture », `sec_about` = « À propos » ; `back_to_tv` = « Retour à la télé » ; `row_server` = « Serveur » ; `row_user` = « Nom d'utilisateur » ; `row_sub` = « Abonnement » ; `sub_active_until` = « Actif · expire le %1$s » ; `sub_no_expiry` = « Actif · sans date d'expiration » ; `sub_inactive` = « Inactif ou expiré » ; `row_channels` = « Liste des chaînes » ; `channels_updated` = « %1$d chaînes · mise à jour il y a %2$s » ; `refresh` = « Actualiser » ; `row_provider` = « Changer de fournisseur » ; `logout` = « Se déconnecter » ; `logout_confirm` = « Se déconnecter et effacer les favoris ? » ; `row_format` = « Format du flux » ; `format_help` = « Auto choisit le format le plus fiable pour cet appareil » ; `format_auto` = « Auto » ; `format_hls` = « HLS » ; `format_ts` = « MPEG-TS » ; `row_reconnect` = « Reconnexion automatique » ; `reconnect_help` = « 5 essais avant de vous proposer un choix » ; `row_resume` = « Reprendre la dernière chaîne au démarrage » ; `row_version` = « Version » ; `row_download` = « Téléchargement et mises à jour » ; `download_url` = « github.com/vladnacht/ipzappeur/releases » ; `m3u_account` = « Playlist M3U ».

- [ ] **Étape 2 : écrire l'écran**

Mise en page de l'écran 5 ÷ 2 : menu gauche 210 dp (Compte, Lecture, À propos ; pas d'entrée « Chaînes »), contenu en cartes `#151B23` rayon 12 dp, lignes de 28 dp séparées par `#2A3441`. Date d'expiration en français `d MMMM yyyy` (`java.text.SimpleDateFormat` avec `Locale.FRENCH`). « Il y a » : minutes si < 1 h, heures si < 1 jour, jours sinon. Format du flux : trois `Button` segmentés, sélectionné plein `#F2F4F7` texte `#0B0F14`. Interrupteurs : `Switch` de tv-material3 s'il existe dans la version utilisée, sinon un `Button` `role = Switch` dessiné comme la maquette. « Se déconnecter » contour `#FF8A65` → confirmation → `controller.stop()`, `prefs.clearAll()`, `cache.delete()`, `onLoggedOut()` (écran Login). Compte M3U : la ligne « Serveur » montre l'URL et « Abonnement » est masquée. `BackHandler` → `onBack()`.

- [ ] **Étape 3 : vérification manuelle**

Depuis le panneau de chaînes → Paramètres : valeurs du compte correctes, « Actualiser » recharge et met la date à « il y a 0 min » ; passer le format sur HLS puis lire une chaîne : `adb logcat -s ExoPlayerImpl` ou le journal du contrôleur montre l'URL `.m3u8` ; couper la reconnexion automatique puis `/cut` : carte avec boutons directs ; « Se déconnecter » → confirmation → écran de connexion, `channels.json` supprimé, relance de l'app → connexion. Capture `/tmp/settings.png`.

- [ ] **Étape 4 : commit**

`feat(ipz): add settings screen with account, playback and logout`.

---

### Task 13: cycle de vie, build release, mesures de performance, README

**Fichiers :**
- Modifier : `MainActivity.kt`, `app/build.gradle.kts`, `app/proguard-rules.pro`
- Créer : `README.md`

**Interfaces :**
- Consomme : `PlayerViewModel.onBackground/onForeground`, `PlayerController.firstFrameMs`, `PlayerController.release`.

- [ ] **Étape 1 : cycle de vie**

`MainActivity.onStop` → `vm.onBackground()` ; `onStart` → `vm.onForeground()` ; `onDestroy` → `graph.player.release()` si `isFinishing`. Vérifier : `KEYCODE_HOME` pendant la lecture → `adb shell dumpsys media.audio_flinger | grep -c ipzappeur` tombe à 0 et le trafic réseau du faux serveur s'arrête (ses journaux ne montrent plus de lecture) ; retour sur l'app → même chaîne.

- [ ] **Étape 2 : build release testable localement**

`app/build.gradle.kts` : `signingConfigs.release` lit `keystore.properties` à la racine s'il existe (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`), sinon utilise la configuration `debug` pour pouvoir tester le build release sur l'émulateur. `proguard-rules.pro` : `-keep class io.github.vladnacht.ipzappeur.data.** { *; }` seulement si le test ci-dessous échoue sur la sérialisation.

```bash
./gradlew assembleRelease && ls -l app/build/outputs/apk/release/app-release.apk
adb install -r app/build/outputs/apk/release/app-release.apk && adb shell am start -n io.github.vladnacht.ipzappeur/.MainActivity
```

Attendu : taille < 15 Mo ; connexion, liste et lecture fonctionnent dans le build release.

- [ ] **Étape 3 : mesures sur l'émulateur à 1 Go**

Ajouter dans `PlayerViewModel` un `Log.i("IpzPerf", "firstFrame=${ms}ms")` sur `firstFrameMs` (gardé en release, une ligne par zapping, sans donnée personnelle). Puis :

```bash
adb shell am force-stop io.github.vladnacht.ipzappeur
adb shell am start -W -n io.github.vladnacht.ipzappeur/.MainActivity | grep TotalTime
adb logcat -d -s IpzPerf | tail -1
for i in $(seq 10); do adb shell input keyevent KEYCODE_DPAD_DOWN; sleep 4; done; adb logcat -d -s IpzPerf | tail -10
adb shell dumpsys meminfo io.github.vladnacht.ipzappeur | grep "TOTAL PSS"
```

Attendu : `TotalTime` + premier `firstFrame` < 4000 ms ; moyenne des dix `firstFrame` < 2000 ms ; `TOTAL PSS` < 200 000 kB ; `gfxinfo` de la tâche 10 < 10 % d'images en retard. Une cible ratée : corriger avant de continuer (tampons, taille des images Coil, recompositions avec `Modifier.layout` inspecté par le Layout Inspector) et consigner la valeur mesurée dans le README.

- [ ] **Étape 4 : README**

`README.md` : ce qu'est IPZappeur (deux phrases, gratuit, apportez votre abonnement) ; installation par clé USB (copier l'APK, ouvrir avec le gestionnaire de fichiers de la télé, autoriser les sources inconnues) ; installation par le navigateur de la télé depuis la page Releases ; première connexion ; touches ; mesures de performance de l'étape 3 avec leur date ; section « Développer » : prérequis, faux serveur, émulateur, `./gradlew installDebug`, tests.

- [ ] **Étape 5 : commit**

`feat(ipz): handle background lifecycle, release build and performance gate` puis `docs(ipz): add README with install guide and measurements`.

---

### Task 14: publication de la v0.1.0 avec le propriétaire

**Fichiers :**
- Modifier : rien dans le code ; `keystore.properties` et le `.jks` restent hors dépôt.

Chaque action tournée vers l'extérieur est confirmée par le propriétaire avant d'être lancée.

- [ ] **Étape 1 : clé de signature, par le propriétaire**

Le propriétaire exécute lui-même, hors de la session, et garde le fichier et les mots de passe en lieu sûr :

```bash
keytool -genkeypair -v -keystore ~/ipzappeur-release.jks -alias ipzappeur -keyalg RSA -keysize 2048 -validity 10000
```

Puis crée `keystore.properties` à la racine du projet avec `storeFile`, `storePassword`, `keyAlias`, `keyPassword`. Le constructeur ne lit ni ne saisit ces valeurs.

- [ ] **Étape 2 : APK signé**

```bash
./gradlew clean assembleRelease && "$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs app/build/outputs/apk/release/app-release.apk | head -3
```

Attendu : `Signer #1 certificate DN` avec les valeurs du propriétaire, pas « Android Debug ».

- [ ] **Étape 3 : dépôt GitHub, PR et release**

Avec l'accord du propriétaire : `gh repo create vladnacht/ipzappeur --private --source . --remote origin` (public ou privé selon son choix) ; pousser `main` et la branche de travail via le skill `conventional-commit` ; ouvrir la PR vers `main` selon la procédure du skill (titre `feat(ipz): IPZappeur Android v1`, corps en deux paragraphes et captures `/tmp/login.png`, `/tmp/infobar.png`, `/tmp/list.png`, `/tmp/cut.png`, `/tmp/settings.png`) ; après fusion : `gh release create v0.1.0 app/build/outputs/apk/release/app-release.apk --title "IPZappeur 0.1.0" --notes-file <notes>`. Le lien de la release est celui du README et de l'écran À propos.

- [ ] **Étape 4 : première installation réelle**

Le propriétaire copie l'APK sur une clé USB, l'installe sur sa télé et se connecte avec son abonnement. Il rapporte : connexion, nombre de chaînes, zapping, une coupure provoquée en débranchant le réseau, reprise après redémarrage. Les écarts deviennent des tickets pour la v0.1.1.
