# Contexte projet — Marc Camera (transfert de session)

> Document créé le 4 décembre 2026 pour transférer le contexte complet vers une
> nouvelle session. Tout ce qui suit est validé et à jour.

---

## 1. Le projet en une phrase

**`Marc-NUNES-FR/Marc-Camera`** est une application caméra Android FOSS
(Kotlin/CameraX) : partie comme fork de `FossifyOrg/Camera`, devenue une app à
part entière (niveau à bulle MIUI, lecteur QR/codes-barres, sélecteurs qualité,
améliorations ✨, fusion de nuit).

## 2. État des dépôts

| Dépôt | Rôle | État |
|---|---|---|
| **`Marc-NUNES-FR/Marc-Camera`** | 🏆 Repo principale (unique repo de travail) | Repo autonome (jamais un fork — détachée via « Leave fork network »), historique **vierge** (« Initial commit ») importé depuis `main` de l'ancienne repo **après** merge de la PR #9, donc contenu complet : Quickie, fusion nuit, sélecteurs. PR **#7 « Rebrand to Marc Camera »** (draft, branche `vibe/rebrand-marc-camera-435b9f`) : README/CONTRIBUTING/fastlane rebrandés + `show_donate_in_about=false` — à merger par l'utilisateur |
| `Marc-NUNES-FR/Marc-Camera-old` | 🗄️ Archive (NE PAS SUPPRIMER) | Ancienne repo (détachée puis renommée). Contient l'historique complet avec les contributeurs Fossify, les PRs #1→#9 (toutes mergées, #9 = fusion nuit + Quickie), les secrets, les tags |
| `Marc-NUNES-FR/Camera` | Ancien nom → redirige | Ne plus utiliser |

**Secrets à recréer dans Marc-Camera** (Settings → Secrets → Actions) :
`SIGNING_KEYSTORE_BASE64`, `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS`,
`SIGNING_KEY_PASSWORD`, `CROWDIN_PERSONAL_TOKEN`.

## 3. Stack et conventions techniques

- **Kotlin**, CameraX **1.6.1** (bundle avec extensions), Material Components,
  **Fossify Commons 7.1.3** (lib `org.fossify:commons` — conservée ; le package
  `org.fossify.camera` reste aussi pour l'instant, le renommer est un gros chantier)
- compileSdk **37**, targetSdk 36, minSdk 29, JDK 17, desugaring 2.1.5, ViewBinding
- **Quickie** : `com.github.T8RIN.QuickieExtended:quickie-foss:1.18.1` via JitPack
  (scan QR/codes-barres, onglet Scan → activity plein écran `ScanCustomCode()`)
- **Detekt `maxIssues: 0`** (`detekt.yml` à la racine) : MagicNumber actif
  (constantes `companion` ou top-level `const` ; ignoreNumbers `-1,0,1,2,42,1000`),
  MaxLineLength 120, LongMethod 120, LongParameterList 10, ReturnCount 4
- Extensions Commons : `beVisibleIf`, `toast`, `copyToClipboard`,
  `ensureBackgroundThread {}` ; strings Commons : `org.fossify.commons.R.string.cancel/ok`
- **Pas de Java/SDK local** → la CI GitHub fait foi. **Ne pas surveiller les runs**
  (pas de sleep/gh run list) : l'utilisateur est notifié des échecs et teste via
  les artifacts du workflow « Build APK »
- **Crowdin** : projet **950975**, URL `fr.crowdin.com/project/marc-camera`,
  `crowdin.yml` à la racine (source `values/`, traduction `%android_code%`).
  Le lien Crowdin dans CONTRIBUTING est correct (slug = marc-camera)

## 4. Règles de collaboration (IMPORTANT)

1. **Langage : français**
2. **« PR vivante »** : toujours garder UNE pull request ouverte, faire des
   **petits commits** ; l'utilisateur merge lui-même — **NE JAMAIS merger soi-même**
3. **Ne pas surveiller la CI** — l'utilisateur notifie les échecs et teste les APK
4. Ne jamais créer de dépôts
5. L'utilisateur teste sur **Redmi Note 14 Pro+ 5G** (HyperOS) et une tablette

## 5. Fonctionnalités implémentées (dans Marc-Camera/main)

- **Niveau gyroscope style MIUI** : croix centrale (verticalité axe optique ±90°) +
  barre au-dessus (roulis), shutter vert quand à plat, couleurs
  `LEVEL_COLOR=rgb(128,230,224)`, `TILTED_COLOR=rgb(240,205,80)`,
  `SHUTTER_LEVEL_GREEN_COLOR=rgb(76,217,100)` ; auto-capture par niveau (±1°),
  délai par défaut 5 s (`config.levelAutoCaptureDecisecs`, 50)
- **Onglet Scan** (3e onglet) : lance Quickie (`ScanCustomCode()`), popup résultat
  (`showBarcodeDialog(text)`), swipe horizontal Photo ↔ Vidéo ↔ Scan,
  pas de photo en mode Scan, réglage scan désactivé → onglet masqué
- **Sélecteurs qualité** : vidéo qualité (720p→8K) + FPS (fps indisponibles grisés
  mais cliquables → bascule vers meilleure qualité supportant ce fps) ;
  photo style vidéo (multi-capteurs `photoSensorId`, Max, formats, Personnalisé
  W×H clampé à `clampCustomSize`, constantes `FORMAT_MAX=-2`, `FORMAT_CUSTOM=-1`) ;
  texte qualité « 1080p · 30 » au lieu de logos
- **Bouton ✨ Améliorations** (icône `ic_sparkles_vector`, layout_top) :
  dialogue `showEnhancementOptions(modes, selected, onSelect)` avec ✓ sur la
  sélection ; modes CameraX Extensions (HDR/Night/Bokeh/Face retouch si
  disponibles sur l'appareil — PAS sur le Redmi de l'utilisateur, toast
  « Aucune amélioration disponible ») + **« Nuit (fusion) »** maison
  (`ENHANCEMENT_NIGHT_FUSION = 100`, toujours dispo, exclu des extensions dans
  `getEffectiveCameraSelector()`)
- **Mode Nuit (fusion) v1** : burst de frames JPEG (`captureFusionBurst` →
  `captureFusionFrame` récursif, garde `isFusionCaptureInProgress`, shutter + son
  une seule fois, fallback si ≥ `MIN_FUSION_FRAMES=2`) →
  `NightFusionProcessor.fuse()` → `FusedImageSaver.save()` (temp file + EXIF
  flip/GPS + MediaStore IS_PENDING / OutputStream / File) ; sortie plafonnée
  ~6 Mpx (`FUSION_MAX_WORKING_PIXELS = 6000000`) ; executor daemon
  `fusionExecutor` shutdown dans `onDestroy(owner)`

## 6. ⚠️ EN COURS : fusion v1.1 (médiane) — CODE PRÊT, À APPLIQUER

**Contexte** : test utilisateur en plein jour avec mouvement → ghosting (doubles
contours) attendu : l'alignement v1 est global (translation), le mouvement
introduit rotation/parallaxe. Décision : **médiane par pixel/canal** + passage à
**3 frames** (vraie médiane, rejette 1 intrus, −25 % de délai).

**Deux fichiers à modifier (rien d'autre) :**

1. `app/src/main/kotlin/org/fossify/camera/helpers/Constants.kt` :
   `const val FUSION_FRAME_COUNT = 3` (était 4)
2. `app/src/main/kotlin/org/fossify/camera/helpers/NightFusionProcessor.kt` :
   remplacer par la version médiane (voir §8 — le fichier complet y est collé)

Notes : `CameraXPreview` ne change pas (`FUSION_FRAME_COUNT` pilote le burst) ;
fallback 2 frames = médiane paire = moyenne des 2 = comportement identique à v1 ;
mémoire : les bitmaps sont recyclés au fur et à mesure (bitmap → IntArray → recycle).

**Reste en v1.2+ (validé mais pas demandé pour l'instant)** : bypass auto plein
jour (luminance moyenne > ~140 → photo simple), flash forcé off pendant le burst,
v2 flux YUV ImageAnalysis (le vrai mode nuit, gros chantier).

## 7. Bugs connus / risques

- **Ghosting de jour en bougeant** : normal en v1 (voir §6)
- Le **Redmi n'expose aucune extension CameraX** (toast « aucune amélioration »)
  → le code extensions est correct, servira sur d'autres appareils
- Signe du roulis sur **tablette paysage** non revalidé depuis le fix display-rotation
- Ultra HD 200 Mpx de l'app Xiaomi : impossible via CameraX (binning/remosaic,
  pipeline propriétaire) — expliqué à l'utilisateur, ne pas retenter

## 8. Fichier complet : `NightFusionProcessor.kt` (version médiane v1.1)

*(À appliquer tel quel — cf. §6)*

```kotlin
package org.fossify.camera.helpers

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayInputStream
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Fuses a burst of JPEG frames into a single denoised bitmap. Frames are
 * globally aligned using a coarse sum of absolute differences on a
 * quarter-resolution grayscale grid, then combined with a per-pixel per-channel
 * median, which rejects the outliers caused by moving objects or slight
 * misalignment (ghosting suppression).
 */
object NightFusionProcessor {

    private const val ALIGNMENT_SCALE = 4
    private const val ALIGNMENT_SEARCH_RADIUS = 16
    private const val ALIGNMENT_GRID_STRIDE = 4
    private const val COLOR_MASK = 0xFF
    private const val ALPHA_SHIFT = 24
    private const val RED_BYTE_SHIFT = 16
    private const val GREEN_BYTE_SHIFT = 8
    private const val EXIF_ROTATE_90 = 90f
    private const val EXIF_ROTATE_180 = 180f
    private const val EXIF_ROTATE_270 = 270f

    fun fuse(jpegs: List<ByteArray>, maxWorkingPixels: Int): Bitmap? {
        val frameSet = decodeFrames(jpegs, maxWorkingPixels) ?: return null
        val frames = frameSet.pixels
        val width = frameSet.width
        val height = frameSet.height

        val quarterWidth = (width + ALIGNMENT_SCALE - 1) / ALIGNMENT_SCALE
        val quarterHeight = (height + ALIGNMENT_SCALE - 1) / ALIGNMENT_SCALE
        val baseGrid = IntArray(quarterWidth * quarterHeight)
        fillGrid(frames.first(), width, baseGrid, quarterWidth, quarterHeight)

        val offsets = mutableListOf(Offset(0, 0))
        val frameGrid = IntArray(quarterWidth * quarterHeight)
        for (index in 1 until frames.size) {
            fillGrid(frames[index], width, frameGrid, quarterWidth, quarterHeight)
            offsets.add(estimateOffset(baseGrid, frameGrid, quarterWidth, quarterHeight))
        }

        val frameCount = frames.size
        val reds = IntArray(frameCount)
        val greens = IntArray(frameCount)
        val blues = IntArray(frameCount)
        val output = IntArray(width * height)

        for (y in 0 until height) {
            for (x in 0 until width) {
                for (frameIndex in frames.indices) {
                    val offsetX = offsets[frameIndex].x
                    val offsetY = offsets[frameIndex].y
                    val sourceX = (x + offsetX).coerceIn(0, width - 1)
                    val sourceY = (y + offsetY).coerceIn(0, height - 1)
                    val pixel = frames[frameIndex][sourceY * width + sourceX]
                    reds[frameIndex] = pixel shr RED_BYTE_SHIFT and COLOR_MASK
                    greens[frameIndex] = pixel shr GREEN_BYTE_SHIFT and COLOR_MASK
                    blues[frameIndex] = pixel and COLOR_MASK
                }
                val red = median(reds)
                val green = median(greens)
                val blue = median(blues)
                output[y * width + x] = COLOR_MASK shl ALPHA_SHIFT or
                    (red shl RED_BYTE_SHIFT) or (green shl GREEN_BYTE_SHIFT) or blue
            }
        }

        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(output, 0, width, 0, 0, width, height)
        return result
    }

    /**
     * Median of the collected values. For an even count the two middle values
     * are averaged, so a two-frame fusion behaves like the previous mean.
     */
    private fun median(values: IntArray): Int {
        for (i in 1 until values.size) {
            val value = values[i]
            var j = i - 1
            while (j >= 0 && values[j] > value) {
                values[j + 1] = values[j]
                j--
            }
            values[j + 1] = value
        }

        val mid = values.size / 2
        return if (values.size % 2 == 1) {
            values[mid]
        } else {
            (values[mid - 1] + values[mid] + 1) shr 1
        }
    }

    private fun decodeFrames(jpegs: List<ByteArray>, maxWorkingPixels: Int): FrameSet? {
        var frames: MutableList<IntArray>? = null
        var targetWidth = 0
        var targetHeight = 0

        for (jpeg in jpegs) {
            val bitmap = decodeUpright(jpeg) ?: continue
            if (frames == null) {
                val scale = if (bitmap.width.toLong() * bitmap.height > maxWorkingPixels) {
                    sqrt(maxWorkingPixels.toDouble() / (bitmap.width.toLong() * bitmap.height))
                } else {
                    1.0
                }
                targetWidth = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
                targetHeight = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
                frames = mutableListOf()
            }

            val scaled = if (bitmap.width == targetWidth && bitmap.height == targetHeight) {
                bitmap
            } else {
                Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
                    .also { if (it != bitmap) bitmap.recycle() }
            }
            val pixels = IntArray(targetWidth * targetHeight)
            scaled.getPixels(pixels, 0, targetWidth, 0, 0, targetWidth, targetHeight)
            scaled.recycle()
            frames.add(pixels)
        }

        if (frames == null || frames.size < MIN_FUSION_FRAMES) {
            return null
        }
        return FrameSet(frames, targetWidth, targetHeight)
    }

    private fun fillGrid(
        pixels: IntArray,
        width: Int,
        grid: IntArray,
        quarterWidth: Int,
        quarterHeight: Int,
    ) {
        for (gy in 0 until quarterHeight) {
            val rowIndex = gy * ALIGNMENT_SCALE * width
            for (gx in 0 until quarterWidth) {
                val pixel = pixels[rowIndex + gx * ALIGNMENT_SCALE]
                val red = pixel shr RED_BYTE_SHIFT and COLOR_MASK
                val green = pixel shr GREEN_BYTE_SHIFT and COLOR_MASK
                val blue = pixel and COLOR_MASK
                grid[gy * quarterWidth + gx] = (red + green + green + blue) shr 2
            }
        }
    }

    private fun estimateOffset(
        baseGrid: IntArray,
        frameGrid: IntArray,
        quarterWidth: Int,
        quarterHeight: Int,
    ): Offset {
        var bestScore = Long.MAX_VALUE
        var bestOffset = Offset(0, 0)
        for (dy in -ALIGNMENT_SEARCH_RADIUS..ALIGNMENT_SEARCH_RADIUS) {
            for (dx in -ALIGNMENT_SEARCH_RADIUS..ALIGNMENT_SEARCH_RADIUS) {
                var score = 0L
                var gy = 0
                while (gy < quarterHeight) {
                    val sampleY = (gy + dy).coerceIn(0, quarterHeight - 1)
                    var gx = 0
                    while (gx < quarterWidth) {
                        val sampleX = (gx + dx).coerceIn(0, quarterWidth - 1)
                        score += abs(
                            baseGrid[gy * quarterWidth + gx] -
                                frameGrid[sampleY * quarterWidth + sampleX]
                        )
                        gx += ALIGNMENT_GRID_STRIDE
                    }
                    gy += ALIGNMENT_GRID_STRIDE
                }
                if (score < bestScore) {
                    bestScore = score
                    bestOffset = Offset(dx, dy)
                }
            }
        }
        return bestOffset
    }

    private fun decodeUpright(jpeg: ByteArray): Bitmap? {
        val bitmap = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size) ?: return null
        val orientation = try {
            ExifInterface(ByteArrayInputStream(jpeg))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (ignored: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(EXIF_ROTATE_90)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(EXIF_ROTATE_180)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(EXIF_ROTATE_270)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        }

        if (matrix.isIdentity) {
            return bitmap
        }

        val upright = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true,
        )
        if (upright != bitmap) {
            bitmap.recycle()
        }
        return upright
    }

    private data class Offset(val x: Int, val y: Int)

    private class FrameSet(val pixels: List<IntArray>, val width: Int, val height: Int)
}
```

## 9. Prochaines étapes (dans l'ordre)

1. **Appliquer la fusion v1.1** (§6 + §8) sur la PR vivante de `Marc-Camera`,
   push, et laisser l'utilisateur tester l'APK :
   - basse lumière, scène statique → débruitage net
   - basse lumière, léger mouvement → ghosting quasi absent (médiane)
   - burst plus rapide (3 frames)
2. **Merger la PR #7** (rebranding) — décision de l'utilisateur
3. Plus tard (si demandé) : bypass plein jour, flash off dans le burst,
   alignement par blocs (v2), flux YUV (v3), éventuel renommage du package
