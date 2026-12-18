package com.lexicon.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.core.graphics.PathParser
import com.lexicon.data.ChildKind
import com.lexicon.data.ChildPage

/** Original editable vector engravings; master artwork/vector/heritage-frontispieces.json. */
private data class EngravingShape(val path:String,val fill:String,val stroke:String,val width:Float)
private data class EngravingPlacement(val objectName:String,val x:Float,val y:Float,val w:Float,val h:Float)
private data class EngravingScene(val setting:String,val items:List<EngravingPlacement>)
private data class EngravingLayer(val path:Path,val fill:String,val stroke:String,val width:Float,val background:Boolean)
private val engravingObjects = mapOf(
    "bookIndex" to listOf(
        EngravingShape("M 10 18 L 78 18 Q 87 18 87 26 L 87 85 L 14 88 Q 8 86 8 80 Z","leather","ink",0.9f),
        EngravingShape("M 15 20 L 74 20 L 74 80 L 15 84 Z","paper","ink",0.8f),
        EngravingShape("M 19 25 L 68 25 L 68 76 L 19 79 Z","light","gold",0.6f),
        EngravingShape("M 74 26 L 91 25 L 91 34 L 74 34 Z","rose","ink",0.6f),
        EngravingShape("M 74 40 L 96 40 L 96 49 L 74 49 Z","sage","ink",0.6f),
        EngravingShape("M 74 55 L 89 55 L 89 65 L 74 65 Z","gold","ink",0.6f),
        EngravingShape("M 24 32 L 62 32 M 24 40 L 55 40 M 24 48 L 62 48 M 24 56 L 58 56 M 24 64 L 61 64","","muted",0.9f),
        EngravingShape("M 9 18 L 14 20 L 14 83 M 12 90 L 88 87","","gold",0.9f)
    ),
    "botanicalTwin" to listOf(
        EngravingShape("M 48 94 Q 38 60 17 15 M 49 94 Q 57 57 83 13","","leaf",1.4f),
        EngravingShape("M 35 60 Q 14 62 12 41 Q 28 42 35 60 Z","sage","ink",0.7f),
        EngravingShape("M 28 44 Q 28 20 10 15 Q 9 34 28 44 Z","leaf","ink",0.7f),
        EngravingShape("M 39 76 Q 18 81 11 64 Q 31 60 39 76 Z","sage","ink",0.7f),
        EngravingShape("M 65 54 Q 81 56 93 35 Q 72 37 65 54 Z","sage","ink",0.7f),
        EngravingShape("M 72 37 Q 73 16 91 8 Q 94 25 72 37 Z","leaf","ink",0.7f),
        EngravingShape("M 56 78 Q 78 80 87 62 Q 67 59 56 78 Z","sage","ink",0.7f),
        EngravingShape("M 30 82 Q 52 89 72 81 L 65 88 Q 48 94 33 89 Z","gold","ink",0.6f),
        EngravingShape("M 21 45 L 34 59 M 19 22 L 28 42 M 79 45 L 66 53 M 83 18 L 73 35 M 17 67 L 38 75 M 80 65 L 57 77","","gold",0.55f)
    ),
    "balance" to listOf(
        EngravingShape("M 46 13 L 54 13 L 54 85 L 46 85 Z","wood","ink",0.8f),
        EngravingShape("M 31 85 Q 50 77 69 85 L 74 93 L 26 93 Z","wood","ink",0.8f),
        EngravingShape("M 9 30 Q 30 23 50 30 Q 70 35 91 30","","gold",2.1f),
        EngravingShape("M 18 28 L 5 63 M 18 28 L 31 63 M 81 31 L 67 66 M 81 31 L 95 66","","ink",0.8f),
        EngravingShape("M 3 63 Q 18 77 33 63 Z","gold","ink",0.9f),
        EngravingShape("M 65 66 Q 81 80 97 66 Z","gold","ink",0.9f),
        EngravingShape("M 44 11 Q 50 2 56 11 L 54 18 L 46 18 Z","gold","ink",0.7f),
        EngravingShape("M 39 89 L 62 89 M 48 23 L 48 78","","gold",0.6f)
    ),
    "rootChart" to listOf(
        EngravingShape("M 9 7 L 91 7 L 91 93 L 9 93 Z","paper","ink",0.8f),
        EngravingShape("M 15 13 L 85 13 L 85 87 L 15 87 Z","light","gold",0.6f),
        EngravingShape("M 50 83 C 49 66 49 51 50 22 M 50 63 Q 34 55 24 35 M 50 53 Q 67 45 76 27 M 50 41 Q 39 34 35 21","","wood",1.5f),
        EngravingShape("M 50 22 Q 38 12 50 15 Q 62 12 50 22 Z","sage","ink",0.6f),
        EngravingShape("M 24 35 Q 12 31 20 23 Q 33 23 24 35 Z","sage","ink",0.6f),
        EngravingShape("M 76 27 Q 70 18 82 17 Q 88 25 76 27 Z","sage","ink",0.6f),
        EngravingShape("M 35 21 Q 25 18 29 13 Q 39 11 35 21 Z","leaf","ink",0.6f),
        EngravingShape("M 50 72 L 35 82 M 50 72 L 64 82 M 50 76 L 45 85 M 50 76 L 56 85","","wood",1f),
        EngravingShape("M 18 69 L 34 69 M 65 65 L 82 65 M 18 75 L 28 75 M 70 71 L 82 71","","muted",0.65f)
    ),
    "quotationSlip" to listOf(
        EngravingShape("M 12 20 L 88 12 L 91 81 L 15 89 Z","paper","ink",0.9f),
        EngravingShape("M 20 27 L 80 21 L 83 74 L 23 80 Z","light","gold",0.6f),
        EngravingShape("M 28 40 Q 21 32 29 29 L 33 31 Q 27 34 31 37 L 34 37 L 34 43 L 28 43 Z","ink","",0f),
        EngravingShape("M 39 39 Q 32 31 40 28 L 44 30 Q 38 33 42 36 L 45 36 L 45 42 L 39 42 Z","ink","",0f),
        EngravingShape("M 29 52 L 74 48 M 29 59 L 70 55 M 30 66 L 74 62","","muted",0.8f),
        EngravingShape("M 70 69 L 75 69 Q 80 78 72 80 L 69 78 Q 74 75 70 73 Z","ink","",0f),
        EngravingShape("M 14 22 L 89 14 M 17 85 L 89 78","","gold",0.8f)
    ),
    "libraryStamp" to listOf(
        EngravingShape("M 27 65 L 73 65 L 80 82 L 80 91 L 20 91 L 20 82 Z","wood","ink",0.8f),
        EngravingShape("M 31 65 Q 31 50 40 43 L 40 31 Q 27 24 36 13 Q 50 3 64 13 Q 73 24 60 31 L 60 43 Q 69 50 69 65 Z","leather","ink",0.9f),
        EngravingShape("M 23 82 L 77 82 L 77 88 L 23 88 Z","gold","ink",0.6f),
        EngravingShape("M 37 19 Q 50 11 63 19 M 44 38 L 56 38 M 35 60 L 65 60","","gold",0.8f),
        EngravingShape("M 7 93 L 93 93 L 93 97 L 7 97 Z","ink","ink",0.6f)
    ),
    "bookmarkRibbon" to listOf(
        EngravingShape("M 27 7 L 73 7 L 73 94 L 50 76 L 27 94 Z","rose","ink",0.9f),
        EngravingShape("M 33 13 L 67 13 L 67 83 L 50 70 L 33 83 Z","","gold",0.8f),
        EngravingShape("M 50 26 Q 39 37 50 48 Q 61 37 50 26 Z","gold","ink",0.6f),
        EngravingShape("M 50 48 L 50 65 M 50 59 Q 39 51 37 58 Q 43 64 50 64 M 50 57 Q 61 49 63 56 Q 57 62 50 62","","gold",0.8f),
        EngravingShape("M 31 8 L 69 8 M 29 91 L 50 74 L 71 91","","light",0.55f)
    ),
    "cardPacket" to listOf(
        EngravingShape("M 16 16 L 80 12 L 88 80 L 24 88 Z","shade","ink",0.8f),
        EngravingShape("M 10 27 L 75 18 L 84 86 L 20 95 Z","paper","ink",0.8f),
        EngravingShape("M 19 9 L 89 21 L 79 87 L 9 75 Z","light","ink",0.8f),
        EngravingShape("M 24 16 L 83 26 L 74 80 L 15 70 Z","","gold",0.7f),
        EngravingShape("M 30 30 L 73 37 M 28 39 L 67 46 M 26 48 L 70 55 M 24 57 L 58 63","","muted",0.9f),
        EngravingShape("M 17 45 L 84 56 L 81 65 L 15 54 Z","sage","ink",0.7f),
        EngravingShape("M 46 49 Q 53 45 59 52 Q 59 59 53 61 Q 46 60 46 49 Z","gold","ink",0.7f)
    ),
    "openBook" to listOf(
        EngravingShape("M 4 31 Q 28 21 50 34 Q 75 21 96 31 L 97 85 Q 74 78 50 91 Q 28 80 3 85 Z","leather","ink",0.8f),
        EngravingShape("M 8 25 Q 29 16 50 28 Q 72 16 92 25 L 92 80 Q 71 73 50 86 Q 28 74 8 80 Z","paper","ink",0.8f),
        EngravingShape("M 50 28 Q 46 56 50 86 Q 54 56 50 28 Z","shade","ink",0.8f),
        EngravingShape("M 13 34 Q 28 28 44 36 M 56 36 Q 73 28 86 34","","muted",0.65f),
        EngravingShape("M 13 41 Q 28 35 44 43 M 56 43 Q 73 35 86 41","","muted",0.65f),
        EngravingShape("M 13 48 Q 28 42 44 50 M 56 50 Q 73 42 86 48","","muted",0.65f),
        EngravingShape("M 13 55 Q 28 49 44 57 M 56 57 Q 73 49 86 55","","muted",0.65f),
        EngravingShape("M 13 62 Q 28 56 44 64 M 56 64 Q 73 56 86 62","","muted",0.65f),
        EngravingShape("M 13 69 Q 28 63 36 71 M 56 71 Q 73 63 77 69","","muted",0.65f),
        EngravingShape("M 4 81 Q 28 77 50 88 Q 75 77 96 81","","gold",1.2f),
        EngravingShape("M 48 30 L 53 30 L 53 83 L 58 94 L 52 90 L 48 95 Z","rose","gold",0.4f)
    ),
    "letter" to listOf(
        EngravingShape("M 5 29 L 95 31 L 92 83 L 8 81 Z","paper","ink",0.8f),
        EngravingShape("M 7 32 L 50 62 L 93 34 M 8 80 L 36 53 M 92 83 L 64 54","","muted",1f),
        EngravingShape("M 42 61 C 42 57.136 45.584 54 50 54 C 54.416 54 58 57.136 58 61 C 58 64.864 54.416 68 50 68 C 45.584 68 42 64.864 42 61 Z","rose","gold",0.65f),
        EngravingShape("M 46 61 L 49 56 L 54 60 L 50 66 Z","","gold",0.9f),
        EngravingShape("M 12 29 L 88 32 M 12 76 L 20 69 M 85 77 L 76 70","","gold",0.65f)
    ),
    "scroll" to listOf(
        EngravingShape("M 19 12 L 80 12 Q 91 15 88 27 Q 84 35 73 31 L 73 80 Q 84 77 89 85 Q 91 96 77 96 L 21 96 Q 11 94 12 82 Q 13 76 22 77 L 22 29 Q 8 31 8 20 Q 8 12 19 12 Z","paper","ink",0.8f),
        EngravingShape("M 19 12 Q 30 16 23 29 M 73 31 Q 66 24 78 17 M 22 77 Q 30 85 20 96 M 73 80 Q 69 88 77 96","","muted",0.65f),
        EngravingShape("M 31 35 L 65 35","","muted",0.65f),
        EngravingShape("M 31 43 L 60 43","","muted",0.65f),
        EngravingShape("M 31 51 L 65 51","","muted",0.65f),
        EngravingShape("M 31 59 L 60 59","","muted",0.65f),
        EngravingShape("M 31 67 L 65 67","","muted",0.65f),
        EngravingShape("M 31 75 L 60 75","","muted",0.65f),
        EngravingShape("M 48 82 L 55 77 L 62 81 L 58 87 L 52 88 Z","gold","ink",0.8f)
    ),
    "quill" to listOf(
        EngravingShape("M 11 93 C 32 63 42 24 92 5 C 87 29 77 51 48 62 L 36 77 L 32 67 Z","light","ink",0.8f),
        EngravingShape("M 11 93 C 31 71 49 43 90 7","","ink",1.2f),
        EngravingShape("M 29 70 Q 36 51 35 44 M 39 60 Q 49 40 48 31 M 47 49 Q 57 29 61 20 M 54 39 L 76 17 M 33 66 Q 55 64 65 54 M 47 49 Q 70 46 78 35 M 58 36 Q 80 30 86 20","","gold",0.65f),
        EngravingShape("M 11 93 L 17 84 L 21 87 Z","ink","ink",0.8f)
    ),
    "inkwell" to listOf(
        EngravingShape("M 19 91 C 19 88.792 32.888 87 50 87 C 67.112 87 81 88.792 81 91 C 81 93.208 67.112 95 50 95 C 32.888 95 19 93.208 19 91 Z","shade","",0f),
        EngravingShape("M 26 43 Q 15 55 16 83 Q 50 96 84 83 Q 86 55 74 43 L 66 35 L 66 23 L 34 23 L 34 35 Z","sky","ink",0.8f),
        EngravingShape("M 23 58 Q 50 51 78 58 L 78 79 Q 50 88 22 79 Z","ink","ink",0.8f),
        EngravingShape("M 30 45 L 36 36 L 36 27 L 45 27 L 45 37 L 39 47 Q 26 59 26 76 L 21 76 Q 21 57 30 45 Z","light","",0f),
        EngravingShape("M 31 23 C 31 19.688 39.512 17 50 17 C 60.488 17 69 19.688 69 23 C 69 26.312 60.488 29 50 29 C 39.512 29 31 26.312 31 23 Z","gold","ink",0.65f),
        EngravingShape("M 38 23 C 38 21.344 43.376 20 50 20 C 56.624 20 62 21.344 62 23 C 62 24.656 56.624 26 50 26 C 43.376 26 38 24.656 38 23 Z","ink","ink",0.65f),
        EngravingShape("M 31 68 L 31 79 M 70 62 L 74 77 M 29 87 Q 50 91 71 86","","gold",0.65f)
    ),
    "books" to listOf(
        EngravingShape("M 8 72 L 82 66 L 94 72 L 92 89 L 18 94 L 7 88 Z","rose","ink",0.8f),
        EngravingShape("M 20 76 L 91 74 L 90 86 L 20 90 Z","paper","ink",0.8f),
        EngravingShape("M 22 80 L 88 78 M 22 85 L 88 83","","muted",0.65f),
        EngravingShape("M 10 77 L 18 80 M 10 84 L 18 87","","gold",1.5f),
        EngravingShape("M 13 50 L 77 44 L 89 50 L 87 67 L 23 72 L 12 66 Z","sage","ink",0.8f),
        EngravingShape("M 25 54 L 86 52 L 85 64 L 25 68 Z","paper","ink",0.8f),
        EngravingShape("M 27 58 L 83 56 M 27 63 L 83 61","","muted",0.65f),
        EngravingShape("M 15 55 L 23 58 M 15 62 L 23 65","","gold",1.5f),
        EngravingShape("M 18 28 L 72 22 L 84 28 L 82 45 L 28 50 L 17 44 Z","wood","ink",0.8f),
        EngravingShape("M 30 32 L 81 30 L 80 42 L 30 46 Z","paper","ink",0.8f),
        EngravingShape("M 32 36 L 78 34 M 32 41 L 78 39","","muted",0.65f),
        EngravingShape("M 20 33 L 28 36 M 20 40 L 28 43","","gold",1.5f)
    ),
    "boundBook" to listOf(
        EngravingShape("M 15 11 L 78 9 L 86 17 L 87 89 L 24 93 L 15 86 Z","leather","ink",0.8f),
        EngravingShape("M 24 17 L 80 16 L 81 86 L 24 89 Z","paper","ink",0.8f),
        EngravingShape("M 25 13 L 82 12 L 82 83 L 25 87 Z","sage","ink",0.8f),
        EngravingShape("M 29 18 L 77 17 L 77 78 L 30 82 Z","","gold",1.2f),
        EngravingShape("M 15 11 L 25 13 L 25 87 L 15 86 Z","wood","ink",0.8f),
        EngravingShape("M 15 24 L 25 25 M 15 38 L 25 39 M 15 66 L 25 67 M 15 79 L 25 80","","gold",1.5f),
        EngravingShape("M 40 45 Q 52 32 66 44 Q 53 61 40 45 Z M 52 37 L 52 55 M 47 44 L 57 44","","gold",1.1f)
    ),
    "spectacles" to listOf(
        EngravingShape("M 5 54 C 5 44.616 14.408 37 26 37 C 37.592 37 47 44.616 47 54 C 47 63.384 37.592 71 26 71 C 14.408 71 5 63.384 5 54 Z","light","ink",0.65f),
        EngravingShape("M 54 54 C 54 44.616 63.408 37 75 37 C 86.592 37 96 44.616 96 54 C 96 63.384 86.592 71 75 71 C 63.408 71 54 63.384 54 54 Z","light","ink",0.65f),
        EngravingShape("M 8 54 C 8 46.272 16.064 40 26 40 C 35.936 40 44 46.272 44 54 C 44 61.728 35.936 68 26 68 C 16.064 68 8 61.728 8 54 Z","","gold",1.6f),
        EngravingShape("M 57 54 C 57 46.272 65.064 40 75 40 C 84.936 40 93 46.272 93 54 C 93 61.728 84.936 68 75 68 C 65.064 68 57 61.728 57 54 Z","","gold",1.6f),
        EngravingShape("M 47 51 Q 50 43 54 51 M 5 48 L 1 30 Q 1 26 9 22 M 95 48 L 99 29 Q 98 25 92 22","","gold",2f),
        EngravingShape("M 13 53 Q 15 42 25 43 M 63 53 Q 65 42 75 43","","paper",1.5f)
    ),
    "lantern" to listOf(
        EngravingShape("M 36 19 Q 26 0 50 2 Q 74 0 64 19","","gold",2f),
        EngravingShape("M 37 18 L 63 18 L 70 29 L 30 29 Z","gold","ink",0.8f),
        EngravingShape("M 28 30 L 72 30 L 82 43 L 18 43 Z","wood","ink",0.8f),
        EngravingShape("M 25 43 L 75 43 L 69 85 L 31 85 Z","light","gold",1.4f),
        EngravingShape("M 49 54 C 41 68 41 74 50 78 C 62 71 56 62 49 54 Z","flame","",0f),
        EngravingShape("M 35 43 L 39 85 M 65 43 L 61 85 M 25 62 L 75 62","","gold",1.6f),
        EngravingShape("M 28 85 L 72 85 L 81 94 L 19 94 Z","wood","ink",0.8f),
        EngravingShape("M 32 90 L 68 90","","gold",1.3f)
    ),
    "candle" to listOf(
        EngravingShape("M 16 91 C 16 87.688 31.232 85 50 85 C 68.768 85 84 87.688 84 91 C 84 94.312 68.768 97 50 97 C 31.232 97 16 94.312 16 91 Z","gold","ink",0.65f),
        EngravingShape("M 21 87 L 79 87 L 80 91 Q 50 99 20 91 Z","wood","ink",0.8f),
        EngravingShape("M 39 37 L 62 37 L 62 86 Q 50 90 39 86 Z","paper","ink",0.8f),
        EngravingShape("M 39 38 Q 44 33 48 39 Q 54 45 62 37 L 61 53 Q 55 46 51 58 L 47 47 L 43 48 Z","light","ink",0.8f),
        EngravingShape("M 50 33 L 50 41","","ink",1f),
        EngravingShape("M 50 6 C 58 19 61 26 50 33 C 39 26 44 17 50 6 Z","flame","gold",0.6f),
        EngravingShape("M 50 17 Q 54 27 50 31 Q 46 27 50 17 Z","light","",0f)
    ),
    "fern" to listOf(
        EngravingShape("M 48 96 Q 56 61 48 11","","leaf",1.4f),
        EngravingShape("M 49 26 Q 38 13 31 10 Q 34 23 49 26 Z","sage","leaf",0.5f),
        EngravingShape("M 49 23 Q 59 9 67 8 Q 64 21 49 23 Z","leaf","sage",0.5f),
        EngravingShape("M 51.524 36 Q 40.524 23 32.524 20 Q 36.524 33 51.524 36 Z","sage","leaf",0.5f),
        EngravingShape("M 51.524 33 Q 61.524 19 70.524 18 Q 66.524 31 51.524 33 Z","leaf","sage",0.5f),
        EngravingShape("M 51.728 46 Q 40.728 33 31.728 30 Q 36.728 43 51.728 46 Z","sage","leaf",0.5f),
        EngravingShape("M 51.728 43 Q 61.728 29 71.728 28 Q 66.728 41 51.728 43 Z","leaf","sage",0.5f),
        EngravingShape("M 49.423 56 Q 38.423 43 28.423 40 Q 34.423 53 49.423 56 Z","sage","leaf",0.5f),
        EngravingShape("M 49.423 53 Q 59.423 39 70.423 38 Q 64.423 51 49.423 53 Z","leaf","sage",0.5f),
        EngravingShape("M 46.73 66 Q 35.73 53 24.73 50 Q 31.73 63 46.73 66 Z","sage","leaf",0.5f),
        EngravingShape("M 46.73 63 Q 56.73 49 68.73 48 Q 61.73 61 46.73 63 Z","leaf","sage",0.5f),
        EngravingShape("M 46.123 76 Q 35.123 63 23.123 60 Q 31.123 73 46.123 76 Z","sage","leaf",0.5f),
        EngravingShape("M 46.123 73 Q 56.123 59 69.123 58 Q 61.123 71 46.123 73 Z","leaf","sage",0.5f),
        EngravingShape("M 48.162 86 Q 37.162 73 24.162 70 Q 33.162 83 48.162 86 Z","sage","leaf",0.5f),
        EngravingShape("M 48.162 83 Q 58.162 69 72.162 68 Q 63.162 81 48.162 83 Z","leaf","sage",0.5f)
    ),
    "flowers" to listOf(
        EngravingShape("M 49 97 Q 47 61 26 23 M 49 97 Q 57 54 70 12 M 49 97 Q 30 78 11 57 M 49 97 Q 65 78 91 48 M 49 97 Q 50 56 48 37","","leaf",1.4f),
        EngravingShape("M 43 76 Q 26 65 17 68 Q 23 81 43 76 Z M 53 70 Q 74 57 84 62 Q 76 75 53 70 Z M 43 55 Q 28 42 22 47 Q 27 60 43 55 Z M 56 53 Q 71 42 80 44 Q 72 56 56 53 Z","sage","leaf",0.8f),
        EngravingShape("M 28.4 23 C 28.4 20.847 29.789 19.1 31.5 19.1 C 33.211 19.1 34.6 20.847 34.6 23 C 34.6 25.153 33.211 26.9 31.5 26.9 C 29.789 26.9 28.4 25.153 28.4 23 Z","light","gold",0.3f),
        EngravingShape("M 26.329 27.3 C 26.329 25.147 27.718 23.4 29.429 23.4 C 31.14 23.4 32.529 25.147 32.529 27.3 C 32.529 29.453 31.14 31.2 29.429 31.2 C 27.718 31.2 26.329 29.453 26.329 27.3 Z","light","gold",0.3f),
        EngravingShape("M 21.676 28.362 C 21.676 26.209 23.065 24.462 24.776 24.462 C 26.487 24.462 27.876 26.209 27.876 28.362 C 27.876 30.515 26.487 32.262 24.776 32.262 C 23.065 32.262 21.676 30.515 21.676 28.362 Z","light","gold",0.3f),
        EngravingShape("M 17.945 25.386 C 17.945 23.234 19.333 21.486 21.045 21.486 C 22.756 21.486 24.145 23.234 24.145 25.386 C 24.145 27.539 22.756 29.286 21.045 29.286 C 19.333 29.286 17.945 27.539 17.945 25.386 Z","light","gold",0.3f),
        EngravingShape("M 17.945 20.614 C 17.945 18.461 19.333 16.714 21.045 16.714 C 22.756 16.714 24.145 18.461 24.145 20.614 C 24.145 22.766 22.756 24.514 21.045 24.514 C 19.333 24.514 17.945 22.766 17.945 20.614 Z","light","gold",0.3f),
        EngravingShape("M 21.676 17.638 C 21.676 15.485 23.065 13.738 24.776 13.738 C 26.487 13.738 27.876 15.485 27.876 17.638 C 27.876 19.791 26.487 21.538 24.776 21.538 C 23.065 21.538 21.676 19.791 21.676 17.638 Z","light","gold",0.3f),
        EngravingShape("M 26.329 18.7 C 26.329 16.547 27.718 14.8 29.429 14.8 C 31.14 14.8 32.529 16.547 32.529 18.7 C 32.529 20.853 31.14 22.6 29.429 22.6 C 27.718 22.6 26.329 20.853 26.329 18.7 Z","light","gold",0.3f),
        EngravingShape("M 22.5 23 C 22.5 21.068 24.068 19.5 26 19.5 C 27.932 19.5 29.5 21.068 29.5 23 C 29.5 24.932 27.932 26.5 26 26.5 C 24.068 26.5 22.5 24.932 22.5 23 Z","gold","wood",0.5f),
        EngravingShape("M 72.4 12 C 72.4 9.847 73.789 8.1 75.5 8.1 C 77.211 8.1 78.6 9.847 78.6 12 C 78.6 14.153 77.211 15.9 75.5 15.9 C 73.789 15.9 72.4 14.153 72.4 12 Z","light","gold",0.3f),
        EngravingShape("M 70.329 16.3 C 70.329 14.147 71.718 12.4 73.429 12.4 C 75.14 12.4 76.529 14.147 76.529 16.3 C 76.529 18.453 75.14 20.2 73.429 20.2 C 71.718 20.2 70.329 18.453 70.329 16.3 Z","light","gold",0.3f),
        EngravingShape("M 65.676 17.362 C 65.676 15.209 67.065 13.462 68.776 13.462 C 70.487 13.462 71.876 15.209 71.876 17.362 C 71.876 19.515 70.487 21.262 68.776 21.262 C 67.065 21.262 65.676 19.515 65.676 17.362 Z","light","gold",0.3f),
        EngravingShape("M 61.945 14.386 C 61.945 12.234 63.333 10.486 65.045 10.486 C 66.756 10.486 68.145 12.234 68.145 14.386 C 68.145 16.539 66.756 18.286 65.045 18.286 C 63.333 18.286 61.945 16.539 61.945 14.386 Z","light","gold",0.3f),
        EngravingShape("M 61.945 9.614 C 61.945 7.461 63.333 5.714 65.045 5.714 C 66.756 5.714 68.145 7.461 68.145 9.614 C 68.145 11.766 66.756 13.514 65.045 13.514 C 63.333 13.514 61.945 11.766 61.945 9.614 Z","light","gold",0.3f),
        EngravingShape("M 65.676 6.638 C 65.676 4.485 67.065 2.738 68.776 2.738 C 70.487 2.738 71.876 4.485 71.876 6.638 C 71.876 8.791 70.487 10.538 68.776 10.538 C 67.065 10.538 65.676 8.791 65.676 6.638 Z","light","gold",0.3f),
        EngravingShape("M 70.329 7.7 C 70.329 5.547 71.718 3.8 73.429 3.8 C 75.14 3.8 76.529 5.547 76.529 7.7 C 76.529 9.853 75.14 11.6 73.429 11.6 C 71.718 11.6 70.329 9.853 70.329 7.7 Z","light","gold",0.3f),
        EngravingShape("M 66.5 12 C 66.5 10.068 68.068 8.5 70 8.5 C 71.932 8.5 73.5 10.068 73.5 12 C 73.5 13.932 71.932 15.5 70 15.5 C 68.068 15.5 66.5 13.932 66.5 12 Z","gold","wood",0.5f),
        EngravingShape("M 13.4 57 C 13.4 54.847 14.789 53.1 16.5 53.1 C 18.211 53.1 19.6 54.847 19.6 57 C 19.6 59.153 18.211 60.9 16.5 60.9 C 14.789 60.9 13.4 59.153 13.4 57 Z","light","gold",0.3f),
        EngravingShape("M 11.329 61.3 C 11.329 59.147 12.718 57.4 14.429 57.4 C 16.14 57.4 17.529 59.147 17.529 61.3 C 17.529 63.453 16.14 65.2 14.429 65.2 C 12.718 65.2 11.329 63.453 11.329 61.3 Z","light","gold",0.3f),
        EngravingShape("M 6.676 62.362 C 6.676 60.209 8.065 58.462 9.776 58.462 C 11.487 58.462 12.876 60.209 12.876 62.362 C 12.876 64.515 11.487 66.262 9.776 66.262 C 8.065 66.262 6.676 64.515 6.676 62.362 Z","light","gold",0.3f),
        EngravingShape("M 2.945 59.386 C 2.945 57.234 4.333 55.486 6.045 55.486 C 7.756 55.486 9.145 57.234 9.145 59.386 C 9.145 61.539 7.756 63.286 6.045 63.286 C 4.333 63.286 2.945 61.539 2.945 59.386 Z","light","gold",0.3f),
        EngravingShape("M 2.945 54.614 C 2.945 52.461 4.333 50.714 6.045 50.714 C 7.756 50.714 9.145 52.461 9.145 54.614 C 9.145 56.766 7.756 58.514 6.045 58.514 C 4.333 58.514 2.945 56.766 2.945 54.614 Z","light","gold",0.3f),
        EngravingShape("M 6.676 51.638 C 6.676 49.485 8.065 47.738 9.776 47.738 C 11.487 47.738 12.876 49.485 12.876 51.638 C 12.876 53.791 11.487 55.538 9.776 55.538 C 8.065 55.538 6.676 53.791 6.676 51.638 Z","light","gold",0.3f),
        EngravingShape("M 11.329 52.7 C 11.329 50.547 12.718 48.8 14.429 48.8 C 16.14 48.8 17.529 50.547 17.529 52.7 C 17.529 54.853 16.14 56.6 14.429 56.6 C 12.718 56.6 11.329 54.853 11.329 52.7 Z","light","gold",0.3f),
        EngravingShape("M 7.5 57 C 7.5 55.068 9.068 53.5 11 53.5 C 12.932 53.5 14.5 55.068 14.5 57 C 14.5 58.932 12.932 60.5 11 60.5 C 9.068 60.5 7.5 58.932 7.5 57 Z","gold","wood",0.5f),
        EngravingShape("M 93.4 48 C 93.4 45.847 94.789 44.1 96.5 44.1 C 98.211 44.1 99.6 45.847 99.6 48 C 99.6 50.153 98.211 51.9 96.5 51.9 C 94.789 51.9 93.4 50.153 93.4 48 Z","light","gold",0.3f),
        EngravingShape("M 91.329 52.3 C 91.329 50.147 92.718 48.4 94.429 48.4 C 96.14 48.4 97.529 50.147 97.529 52.3 C 97.529 54.453 96.14 56.2 94.429 56.2 C 92.718 56.2 91.329 54.453 91.329 52.3 Z","light","gold",0.3f),
        EngravingShape("M 86.676 53.362 C 86.676 51.209 88.065 49.462 89.776 49.462 C 91.487 49.462 92.876 51.209 92.876 53.362 C 92.876 55.515 91.487 57.262 89.776 57.262 C 88.065 57.262 86.676 55.515 86.676 53.362 Z","light","gold",0.3f),
        EngravingShape("M 82.945 50.386 C 82.945 48.234 84.333 46.486 86.045 46.486 C 87.756 46.486 89.145 48.234 89.145 50.386 C 89.145 52.539 87.756 54.286 86.045 54.286 C 84.333 54.286 82.945 52.539 82.945 50.386 Z","light","gold",0.3f),
        EngravingShape("M 82.945 45.614 C 82.945 43.461 84.333 41.714 86.045 41.714 C 87.756 41.714 89.145 43.461 89.145 45.614 C 89.145 47.766 87.756 49.514 86.045 49.514 C 84.333 49.514 82.945 47.766 82.945 45.614 Z","light","gold",0.3f),
        EngravingShape("M 86.676 42.638 C 86.676 40.485 88.065 38.738 89.776 38.738 C 91.487 38.738 92.876 40.485 92.876 42.638 C 92.876 44.791 91.487 46.538 89.776 46.538 C 88.065 46.538 86.676 44.791 86.676 42.638 Z","light","gold",0.3f),
        EngravingShape("M 91.329 43.7 C 91.329 41.547 92.718 39.8 94.429 39.8 C 96.14 39.8 97.529 41.547 97.529 43.7 C 97.529 45.853 96.14 47.6 94.429 47.6 C 92.718 47.6 91.329 45.853 91.329 43.7 Z","light","gold",0.3f),
        EngravingShape("M 87.5 48 C 87.5 46.068 89.068 44.5 91 44.5 C 92.932 44.5 94.5 46.068 94.5 48 C 94.5 49.932 92.932 51.5 91 51.5 C 89.068 51.5 87.5 49.932 87.5 48 Z","gold","wood",0.5f),
        EngravingShape("M 50.4 37 C 50.4 34.847 51.789 33.1 53.5 33.1 C 55.211 33.1 56.6 34.847 56.6 37 C 56.6 39.153 55.211 40.9 53.5 40.9 C 51.789 40.9 50.4 39.153 50.4 37 Z","light","gold",0.3f),
        EngravingShape("M 48.329 41.3 C 48.329 39.147 49.718 37.4 51.429 37.4 C 53.14 37.4 54.529 39.147 54.529 41.3 C 54.529 43.453 53.14 45.2 51.429 45.2 C 49.718 45.2 48.329 43.453 48.329 41.3 Z","light","gold",0.3f),
        EngravingShape("M 43.676 42.362 C 43.676 40.209 45.065 38.462 46.776 38.462 C 48.487 38.462 49.876 40.209 49.876 42.362 C 49.876 44.515 48.487 46.262 46.776 46.262 C 45.065 46.262 43.676 44.515 43.676 42.362 Z","light","gold",0.3f),
        EngravingShape("M 39.945 39.386 C 39.945 37.234 41.333 35.486 43.045 35.486 C 44.756 35.486 46.145 37.234 46.145 39.386 C 46.145 41.539 44.756 43.286 43.045 43.286 C 41.333 43.286 39.945 41.539 39.945 39.386 Z","light","gold",0.3f),
        EngravingShape("M 39.945 34.614 C 39.945 32.461 41.333 30.714 43.045 30.714 C 44.756 30.714 46.145 32.461 46.145 34.614 C 46.145 36.766 44.756 38.514 43.045 38.514 C 41.333 38.514 39.945 36.766 39.945 34.614 Z","light","gold",0.3f),
        EngravingShape("M 43.676 31.638 C 43.676 29.485 45.065 27.738 46.776 27.738 C 48.487 27.738 49.876 29.485 49.876 31.638 C 49.876 33.791 48.487 35.538 46.776 35.538 C 45.065 35.538 43.676 33.791 43.676 31.638 Z","light","gold",0.3f),
        EngravingShape("M 48.329 32.7 C 48.329 30.547 49.718 28.8 51.429 28.8 C 53.14 28.8 54.529 30.547 54.529 32.7 C 54.529 34.853 53.14 36.6 51.429 36.6 C 49.718 36.6 48.329 34.853 48.329 32.7 Z","light","gold",0.3f),
        EngravingShape("M 44.5 37 C 44.5 35.068 46.068 33.5 48 33.5 C 49.932 33.5 51.5 35.068 51.5 37 C 51.5 38.932 49.932 40.5 48 40.5 C 46.068 40.5 44.5 38.932 44.5 37 Z","gold","wood",0.5f)
    ),
    "vase" to listOf(
        EngravingShape("M 35 46 L 65 46 L 63 57 Q 82 68 73 86 Q 65 97 50 97 Q 35 97 27 86 Q 18 68 37 57 Z","sky","ink",0.8f),
        EngravingShape("M 34 46 C 34 43.792 41.168 42 50 42 C 58.832 42 66 43.792 66 46 C 66 48.208 58.832 50 50 50 C 41.168 50 34 48.208 34 46 Z","paper","ink",0.65f),
        EngravingShape("M 32 70 Q 49 82 70 69 M 29 79 Q 50 91 73 78","","gold",1f),
        EngravingShape("M 50 46 Q 43 25 27 10 M 50 46 Q 58 25 73 7 M 48 42 L 47 3","","leaf",1.5f),
        EngravingShape("M 41 29 Q 25 20 18 24 Q 26 36 41 29 Z M 57 28 Q 75 17 82 22 Q 77 35 57 28 Z","sage","ink",0.8f),
        EngravingShape("M 20 10 C 20 6.688 23.136 4 27 4 C 30.864 4 34 6.688 34 10 C 34 13.312 30.864 16 27 16 C 23.136 16 20 13.312 20 10 Z","rose","gold",0.65f),
        EngravingShape("M 66 7 C 66 3.688 69.136 1 73 1 C 76.864 1 80 3.688 80 7 C 80 10.312 76.864 13 73 13 C 69.136 13 66 10.312 66 7 Z","light","gold",0.65f),
        EngravingShape("M 42 3 C 42 0.24 44.24 -2 47 -2 C 49.76 -2 52 0.24 52 3 C 52 5.76 49.76 8 47 8 C 44.24 8 42 5.76 42 3 Z","light","gold",0.65f)
    ),
    "compass" to listOf(
        EngravingShape("M 11 54 C 11 32.472 28.472 15 50 15 C 71.528 15 89 32.472 89 54 C 89 75.528 71.528 93 50 93 C 28.472 93 11 75.528 11 54 Z","gold","ink",0.65f),
        EngravingShape("M 16 54 C 16 35.232 31.232 20 50 20 C 68.768 20 84 35.232 84 54 C 84 72.768 68.768 88 50 88 C 31.232 88 16 72.768 16 54 Z","paper","ink",0.65f),
        EngravingShape("M 21 54 C 21 37.992 33.992 25 50 25 C 66.008 25 79 37.992 79 54 C 79 70.008 66.008 83 50 83 C 33.992 83 21 70.008 21 54 Z","","muted",0.65f),
        EngravingShape("M 50 22 L 58 46 L 82 54 L 58 62 L 50 86 L 42 62 L 18 54 L 42 46 Z","sky","ink",0.8f),
        EngravingShape("M 50 22 L 58 46 L 50 54 L 42 46 Z","rose","ink",0.8f),
        EngravingShape("M 50 86 L 42 62 L 50 54 L 58 62 Z","sage","ink",0.8f),
        EngravingShape("M 46 54 C 46 51.792 47.792 50 50 50 C 52.208 50 54 51.792 54 54 C 54 56.208 52.208 58 50 58 C 47.792 58 46 56.208 46 54 Z","gold","ink",0.65f),
        EngravingShape("M 42 16 L 42 7 Q 50 0 58 7 L 58 16","","gold",2f),
        EngravingShape("M 50 29 L 50 25","","ink",0.65f),
        EngravingShape("M 62.5 32.349 L 64.5 28.885","","ink",0.65f),
        EngravingShape("M 71.651 41.5 L 75.115 39.5","","ink",0.65f),
        EngravingShape("M 75 54 L 79 54","","ink",0.65f),
        EngravingShape("M 71.651 66.5 L 75.115 68.5","","ink",0.65f),
        EngravingShape("M 62.5 75.651 L 64.5 79.115","","ink",0.65f),
        EngravingShape("M 50 79 L 50 83","","ink",0.65f),
        EngravingShape("M 37.5 75.651 L 35.5 79.115","","ink",0.65f),
        EngravingShape("M 28.349 66.5 L 24.885 68.5","","ink",0.65f),
        EngravingShape("M 25 54 L 21 54","","ink",0.65f),
        EngravingShape("M 28.349 41.5 L 24.885 39.5","","ink",0.65f),
        EngravingShape("M 37.5 32.349 L 35.5 28.885","","ink",0.65f)
    ),
    "globe" to listOf(
        EngravingShape("M 16 43 C 16 23.68 31.232 8 50 8 C 68.768 8 84 23.68 84 43 C 84 62.32 68.768 78 50 78 C 31.232 78 16 62.32 16 43 Z","sky","ink",0.65f),
        EngravingShape("M 20 27 Q 39 15 45 26 L 41 37 L 28 39 L 32 49 L 19 48 Z M 56 18 L 71 23 L 77 35 L 65 42 L 73 53 L 67 69 L 53 70 L 51 56 L 58 48 L 49 37 Z","sage","leaf",0.5f),
        EngravingShape("M 50 8 C 26 22 26 65 50 78 C 74 65 74 22 50 8 Z M 16 43 L 84 43 M 20 29 Q 50 42 80 29 M 20 57 Q 50 45 80 57 M 50 8 L 50 78","","gold",0.65f),
        EngravingShape("M 78 8 Q 110 58 61 82 Q 35 93 19 74","","gold",2.5f),
        EngravingShape("M 50 82 L 50 93 M 27 97 L 74 97","","wood",3f),
        EngravingShape("M 27 95 C 27 93.344 37.304 92 50 92 C 62.696 92 73 93.344 73 95 C 73 96.656 62.696 98 50 98 C 37.304 98 27 96.656 27 95 Z","wood","ink",0.65f)
    ),
    "map" to listOf(
        EngravingShape("M 5 20 L 31 10 L 64 20 L 95 8 L 95 79 L 64 91 L 31 81 L 5 92 Z","paper","ink",0.8f),
        EngravingShape("M 31 10 L 31 81 M 64 20 L 64 91","","muted",0.65f),
        EngravingShape("M 8 47 Q 25 32 40 46 Q 53 58 65 42 Q 80 33 92 52","","sky",3f),
        EngravingShape("M 10 25 L 23 18 L 29 33 L 17 39 Z M 49 54 L 58 45 L 70 56 L 63 68 L 51 66 Z M 76 17 L 90 12 L 90 28 L 80 32 Z","sage","leaf",0.5f),
        EngravingShape("M 12 77 L 25 66 L 45 71 L 58 37 L 80 45 L 87 31","","rose",1.2f),
        EngravingShape("M 9.5 77 C 9.5 75.62 10.62 74.5 12 74.5 C 13.38 74.5 14.5 75.62 14.5 77 C 14.5 78.38 13.38 79.5 12 79.5 C 10.62 79.5 9.5 78.38 9.5 77 Z","rose","ink",0.65f),
        EngravingShape("M 84.5 31 C 84.5 29.62 85.62 28.5 87 28.5 C 88.38 28.5 89.5 29.62 89.5 31 C 89.5 32.38 88.38 33.5 87 33.5 C 85.62 33.5 84.5 32.38 84.5 31 Z","rose","ink",0.65f)
    ),
    "clock" to listOf(
        EngravingShape("M 25 5 L 75 5 L 79 11 L 78 86 L 89 91 L 89 97 L 11 97 L 11 91 L 22 86 L 21 11 Z","wood","ink",0.8f),
        EngravingShape("M 30 13 L 70 13 L 73 49 L 28 49 Z","gold","ink",0.8f),
        EngravingShape("M 31 31 C 31 20.512 39.512 12 50 12 C 60.488 12 69 20.512 69 31 C 69 41.488 60.488 50 50 50 C 39.512 50 31 41.488 31 31 Z","paper","ink",0.65f),
        EngravingShape("M 50 16 L 50 13","","ink",0.65f),
        EngravingShape("M 57.5 18.01 L 59 15.412","","ink",0.65f),
        EngravingShape("M 62.99 23.5 L 65.588 22","","ink",0.65f),
        EngravingShape("M 65 31 L 68 31","","ink",0.65f),
        EngravingShape("M 62.99 38.5 L 65.588 40","","ink",0.65f),
        EngravingShape("M 57.5 43.99 L 59 46.588","","ink",0.65f),
        EngravingShape("M 50 46 L 50 49","","ink",0.65f),
        EngravingShape("M 42.5 43.99 L 41 46.588","","ink",0.65f),
        EngravingShape("M 37.01 38.5 L 34.412 40","","ink",0.65f),
        EngravingShape("M 35 31 L 32 31","","ink",0.65f),
        EngravingShape("M 37.01 23.5 L 34.412 22","","ink",0.65f),
        EngravingShape("M 42.5 18.01 L 41 15.412","","ink",0.65f),
        EngravingShape("M 50 31 L 50 19 M 50 31 L 61 35","","ink",1.7f),
        EngravingShape("M 48 31 C 48 29.896 48.896 29 50 29 C 51.104 29 52 29.896 52 31 C 52 32.104 51.104 33 50 33 C 48.896 33 48 32.104 48 31 Z","gold","ink",0.65f),
        EngravingShape("M 32 54 L 68 54 L 68 85 L 32 85 Z","sky","ink",0.8f),
        EngravingShape("M 50 55 L 50 75","","gold",1.4f),
        EngravingShape("M 41 76 C 41 72.136 45.032 69 50 69 C 54.968 69 59 72.136 59 76 C 59 79.864 54.968 83 50 83 C 45.032 83 41 79.864 41 76 Z","gold","ink",0.65f)
    ),
    "hourglass" to listOf(
        EngravingShape("M 14 9 L 86 9 L 86 18 L 14 18 Z M 14 83 L 86 83 L 86 93 L 14 93 Z","wood","ink",0.8f),
        EngravingShape("M 24 19 L 24 82 M 76 19 L 76 82","","gold",2f),
        EngravingShape("M 31 19 C 31 34 35 44 48 50 C 35 58 31 68 31 82 L 69 82 C 69 68 65 58 52 50 C 65 44 69 34 69 19 Z","light","gold",1.4f),
        EngravingShape("M 34 29 L 66 29 Q 64 41 50 48 Q 36 41 34 29 Z M 34 80 Q 50 59 66 80 Z","gold","",0f),
        EngravingShape("M 50 51 L 50 64 M 35 22 L 38 35 M 34 67 L 37 78","","gold",0.65f)
    ),
    "calendar" to listOf(
        EngravingShape("M 12 14 L 87 14 L 92 87 L 8 87 Z","wood","ink",0.8f),
        EngravingShape("M 14 20 L 83 20 L 86 81 L 13 81 Z","paper","ink",0.8f),
        EngravingShape("M 14 20 L 83 20 L 84 35 L 13 35 Z","sage","ink",0.8f),
        EngravingShape("M 29 20 L 29 10 Q 35 5 40 10 L 40 20 M 60 20 L 60 10 Q 66 5 71 10 L 71 20","","gold",2f),
        EngravingShape("M 18 41 L 81 41","","muted",0.65f),
        EngravingShape("M 18 49 L 81 49","","muted",0.65f),
        EngravingShape("M 18 57 L 81 57","","muted",0.65f),
        EngravingShape("M 18 65 L 81 65","","muted",0.65f),
        EngravingShape("M 18 73 L 81 73","","muted",0.65f),
        EngravingShape("M 18 41 L 18 73","","muted",0.65f),
        EngravingShape("M 28.4 41 L 28.4 73","","muted",0.65f),
        EngravingShape("M 38.8 41 L 38.8 73","","muted",0.65f),
        EngravingShape("M 49.2 41 L 49.2 73","","muted",0.65f),
        EngravingShape("M 59.6 41 L 59.6 73","","muted",0.65f),
        EngravingShape("M 70 41 L 70 73","","muted",0.65f),
        EngravingShape("M 80.4 41 L 80.4 73","","muted",0.65f),
        EngravingShape("M 40 57 C 40 54.792 41.792 53 44 53 C 46.208 53 48 54.792 48 57 C 48 59.208 46.208 61 44 61 C 41.792 61 40 59.208 40 57 Z","rose","gold",0.65f),
        EngravingShape("M 61.5 65 C 61.5 63.068 63.068 61.5 65 61.5 C 66.932 61.5 68.5 63.068 68.5 65 C 68.5 66.932 66.932 68.5 65 68.5 C 63.068 68.5 61.5 66.932 61.5 65 Z","sage","leaf",0.65f)
    ),
    "cabinet" to listOf(
        EngravingShape("M 12 6 L 87 6 L 87 91 L 12 91 Z","wood","ink",0.8f),
        EngravingShape("M 8 3 L 92 3 L 92 11 L 8 11 Z M 12 91 L 23 91 L 21 97 L 12 97 Z M 76 91 L 87 91 L 87 97 L 78 97 Z","leather","ink",0.8f),
        EngravingShape("M 18 15 L 48 15 L 48 34 L 18 34 Z","sage","ink",0.8f),
        EngravingShape("M 26 19 L 40 19 L 40 25 L 26 25 Z","paper","gold",0.6f),
        EngravingShape("M 30 29 C 30 28.117 31.344 27.4 33 27.4 C 34.656 27.4 36 28.117 36 29 C 36 29.883 34.656 30.6 33 30.6 C 31.344 30.6 30 29.883 30 29 Z","gold","ink",0.65f),
        EngravingShape("M 53 15 L 83 15 L 83 34 L 53 34 Z","sage","ink",0.8f),
        EngravingShape("M 61 19 L 75 19 L 75 25 L 61 25 Z","paper","gold",0.6f),
        EngravingShape("M 65 29 C 65 28.117 66.344 27.4 68 27.4 C 69.656 27.4 71 28.117 71 29 C 71 29.883 69.656 30.6 68 30.6 C 66.344 30.6 65 29.883 65 29 Z","gold","ink",0.65f),
        EngravingShape("M 18 37 L 48 37 L 48 56 L 18 56 Z","sage","ink",0.8f),
        EngravingShape("M 26 41 L 40 41 L 40 47 L 26 47 Z","paper","gold",0.6f),
        EngravingShape("M 30 51 C 30 50.117 31.344 49.4 33 49.4 C 34.656 49.4 36 50.117 36 51 C 36 51.883 34.656 52.6 33 52.6 C 31.344 52.6 30 51.883 30 51 Z","gold","ink",0.65f),
        EngravingShape("M 53 37 L 83 37 L 83 56 L 53 56 Z","sage","ink",0.8f),
        EngravingShape("M 61 41 L 75 41 L 75 47 L 61 47 Z","paper","gold",0.6f),
        EngravingShape("M 65 51 C 65 50.117 66.344 49.4 68 49.4 C 69.656 49.4 71 50.117 71 51 C 71 51.883 69.656 52.6 68 52.6 C 66.344 52.6 65 51.883 65 51 Z","gold","ink",0.65f),
        EngravingShape("M 18 59 L 48 59 L 48 78 L 18 78 Z","sage","ink",0.8f),
        EngravingShape("M 26 63 L 40 63 L 40 69 L 26 69 Z","paper","gold",0.6f),
        EngravingShape("M 30 73 C 30 72.117 31.344 71.4 33 71.4 C 34.656 71.4 36 72.117 36 73 C 36 73.883 34.656 74.6 33 74.6 C 31.344 74.6 30 73.883 30 73 Z","gold","ink",0.65f),
        EngravingShape("M 53 59 L 83 59 L 83 78 L 53 78 Z","sage","ink",0.8f),
        EngravingShape("M 61 63 L 75 63 L 75 69 L 61 69 Z","paper","gold",0.6f),
        EngravingShape("M 65 73 C 65 72.117 66.344 71.4 68 71.4 C 69.656 71.4 71 72.117 71 73 C 71 73.883 69.656 74.6 68 74.6 C 66.344 74.6 65 73.883 65 73 Z","gold","ink",0.65f),
        EngravingShape("M 18 81 L 48 81 L 48 100 L 18 100 Z","sage","ink",0.8f),
        EngravingShape("M 26 85 L 40 85 L 40 91 L 26 91 Z","paper","gold",0.6f),
        EngravingShape("M 30 95 C 30 94.117 31.344 93.4 33 93.4 C 34.656 93.4 36 94.117 36 95 C 36 95.883 34.656 96.6 33 96.6 C 31.344 96.6 30 95.883 30 95 Z","gold","ink",0.65f),
        EngravingShape("M 53 81 L 83 81 L 83 100 L 53 100 Z","sage","ink",0.8f),
        EngravingShape("M 61 85 L 75 85 L 75 91 L 61 91 Z","paper","gold",0.6f),
        EngravingShape("M 65 95 C 65 94.117 66.344 93.4 68 93.4 C 69.656 93.4 71 94.117 71 95 C 71 95.883 69.656 96.6 68 96.6 C 66.344 96.6 65 95.883 65 95 Z","gold","ink",0.65f)
    ),
    "chest" to listOf(
        EngravingShape("M 8 38 Q 16 11 50 11 Q 84 11 92 38 L 92 82 Q 51 96 8 82 Z","wood","ink",0.8f),
        EngravingShape("M 8 38 Q 50 48 92 38 L 92 82 Q 50 96 8 82 Z","leather","ink",0.8f),
        EngravingShape("M 8 38 Q 50 48 92 38 L 92 48 Q 50 58 8 48 Z M 22 15 L 30 13 L 30 88 L 22 86 Z M 71 13 L 79 15 L 79 86 L 71 88 Z M 44 43 L 58 43 L 60 63 L 43 63 Z","gold","ink",0.8f),
        EngravingShape("M 48 52 C 48 50.344 49.344 49 51 49 C 52.656 49 54 50.344 54 52 C 54 53.656 52.656 55 51 55 C 49.344 55 48 53.656 48 52 Z","ink","ink",0.65f),
        EngravingShape("M 51 53 L 49 59 L 53 59 Z","ink","ink",0.8f),
        EngravingShape("M 34 73 L 66 73 M 35 20 Q 50 14 66 20","","muted",0.65f)
    ),
    "key" to listOf(
        EngravingShape("M 4 26 C 4 14.96 13.856 6 26 6 C 38.144 6 48 14.96 48 26 C 48 37.04 38.144 46 26 46 C 13.856 46 4 37.04 4 26 Z","gold","ink",0.65f),
        EngravingShape("M 14 26 C 14 19.928 19.376 15 26 15 C 32.624 15 38 19.928 38 26 C 38 32.072 32.624 37 26 37 C 19.376 37 14 32.072 14 26 Z","shade","ink",0.65f),
        EngravingShape("M 39 39 L 91 84 L 86 91 L 76 82 L 69 89 L 60 82 L 66 75 L 57 67 L 50 74 L 44 67 L 51 61 L 33 45 Z","gold","ink",0.8f),
        EngravingShape("M 40 45 L 84 84","","light",1.2f),
        EngravingShape("M 9 26 C 9 17.72 16.616 11 26 11 C 35.384 11 43 17.72 43 26 C 43 34.28 35.384 41 26 41 C 16.616 41 9 34.28 9 26 Z","","wood",0.65f)
    ),
    "bell" to listOf(
        EngravingShape("M 44 14 Q 37 2 50 2 Q 63 2 56 14 Z M 50 12 C 22 14 26 42 21 62 Q 15 76 8 81 Q 50 91 92 81 Q 85 76 79 62 C 74 42 78 14 50 12 Z","gold","ink",0.8f),
        EngravingShape("M 15 76 Q 50 84 85 76 L 92 81 Q 50 91 8 81 Z","wood","ink",0.8f),
        EngravingShape("M 41 88 C 41 84.136 45.032 81 50 81 C 54.968 81 59 84.136 59 88 C 59 91.864 54.968 95 50 95 C 45.032 95 41 91.864 41 88 Z","gold","ink",0.65f),
        EngravingShape("M 33 28 Q 26 56 23 66 M 39 20 Q 33 38 33 48","","light",1.7f)
    ),
    "lock" to listOf(
        EngravingShape("M 25 39 L 25 22 Q 25 5 50 5 Q 75 5 75 22 L 75 39 L 66 39 L 66 22 Q 65 14 50 14 Q 35 14 34 22 L 34 39 Z","gold","ink",0.8f),
        EngravingShape("M 18 37 Q 50 31 82 37 L 82 88 Q 50 97 18 88 Z","wood","ink",0.8f),
        EngravingShape("M 24 43 Q 50 39 76 43 L 76 82 Q 50 88 24 82 Z","gold","ink",0.8f),
        EngravingShape("M 44 58 C 44 54.688 46.688 52 50 52 C 53.312 52 56 54.688 56 58 C 56 61.312 53.312 64 50 64 C 46.688 64 44 61.312 44 58 Z","ink","ink",0.65f),
        EngravingShape("M 48 60 L 45 73 L 55 73 L 52 60 Z","ink","ink",0.8f),
        EngravingShape("M 29 47 L 29 77 M 71 47 L 71 77","","light",1.2f)
    ),
    "window" to listOf(
        EngravingShape("M 12 96 L 12 29 Q 12 5 50 5 Q 88 5 88 29 L 88 96 Z","stone","ink",0.8f),
        EngravingShape("M 20 87 L 20 30 Q 20 13 50 13 Q 80 13 80 30 L 80 87 Z","sky","ink",0.8f),
        EngravingShape("M 20 60 Q 35 41 48 56 Q 62 37 80 56 L 80 87 L 20 87 Z","sage","",0f),
        EngravingShape("M 20 71 Q 41 65 50 73 Q 65 60 80 70 L 80 87 L 20 87 Z","leaf","",0f),
        EngravingShape("M 55 31 C 55 26.584 58.584 23 63 23 C 67.416 23 71 26.584 71 31 C 71 35.416 67.416 39 63 39 C 58.584 39 55 35.416 55 31 Z","flame","",0f),
        EngravingShape("M 50 13 L 50 87 M 20 44 L 80 44 M 20 65 L 80 65","","wood",2f),
        EngravingShape("M 8 87 L 92 87 L 96 96 L 4 96 Z","wood","ink",0.8f),
        EngravingShape("M 12 30 L 20 30 M 12 50 L 20 50 M 12 70 L 20 70 M 80 30 L 88 30 M 80 50 L 88 50 M 80 70 L 88 70","","muted",0.65f)
    ),
    "cottage" to listOf(
        EngravingShape("M 13 40 L 13 88 L 86 88 L 86 38 Z","stone","ink",0.8f),
        EngravingShape("M 4 42 L 48 9 L 97 41 L 91 48 L 48 20 L 11 49 Z","leather","ink",0.8f),
        EngravingShape("M 73 23 L 73 9 L 83 9 L 83 30 Z","stone","ink",0.8f),
        EngravingShape("M 41 58 Q 50 51 59 58 L 59 88 L 41 88 Z","wood","ink",0.8f),
        EngravingShape("M 20 51 L 35 51 L 35 66 L 20 66 Z M 66 51 L 80 51 L 80 66 L 66 66 Z","light","ink",0.8f),
        EngravingShape("M 27.5 51 L 27.5 66 M 20 58.5 L 35 58.5 M 73 51 L 73 66 M 66 58.5 L 80 58.5","","wood",1.1f),
        EngravingShape("M 17 74 L 29 74 M 67 76 L 79 76 M 19 82 L 38 82 M 61 82 L 83 82 M 22 43 L 33 43 M 63 43 L 77 43 M 28 34 L 48 19 L 68 33 M 15 42 L 33 29 M 65 29 L 84 42","","muted",0.65f),
        EngravingShape("M 7 88 Q 15 76 22 88 L 41 91 L 60 91 L 85 88 Q 94 76 99 89 Z","sage","leaf",0.5f)
    ),
    "bridge" to listOf(
        EngravingShape("M 2 44 Q 49 9 98 44 L 98 56 L 82 56 L 82 91 L 68 91 L 68 69 Q 50 38 32 69 L 32 91 L 18 91 L 18 56 L 2 56 Z","stone","ink",0.8f),
        EngravingShape("M 2 44 Q 49 9 98 44 L 98 50 Q 49 17 2 50 Z","wood","ink",0.8f),
        EngravingShape("M 32 69 Q 50 38 68 69","","ink",2f),
        EngravingShape("M 9 48 L 9 55 M 20 40 L 20 47 M 34 34 L 34 41 M 50 29 L 50 37 M 66 34 L 66 41 M 80 40 L 80 47 M 91 48 L 91 55 M 18 70 L 32 70 M 18 80 L 32 80 M 68 70 L 82 70 M 68 80 L 82 80","","muted",0.65f),
        EngravingShape("M 5 94 Q 20 88 38 94 Q 55 99 72 94 Q 85 88 97 94","","sky",1.5f)
    ),
    "tree" to listOf(
        EngravingShape("M 47 96 L 48 46 L 35 27 L 39 25 L 51 39 L 62 20 L 65 22 L 54 46 L 55 96 Z","wood","ink",0.8f),
        EngravingShape("M 51 47 Q 30 46 26 27 Q 11 22 18 12 Q 31 1 43 10 Q 49 0 65 6 Q 82 2 86 18 Q 100 27 87 38 Q 88 53 69 52 Q 60 60 51 47 Z","sage","leaf",0.8f),
        EngravingShape("M 48 40 Q 40 27 29 20 M 54 42 Q 66 28 75 20 M 50 34 L 52 12 M 46 49 L 40 33 M 57 46 L 76 36","","leaf",0.65f),
        EngravingShape("M 27 94 Q 44 87 51 91 Q 61 87 76 94 Z","sage","",0f)
    ),
    "gate" to listOf(
        EngravingShape("M 12 15 L 25 15 L 25 96 L 12 96 Z M 75 15 L 88 15 L 88 96 L 75 96 Z","stone","ink",0.8f),
        EngravingShape("M 8 12 L 29 12 L 29 18 L 8 18 Z M 71 12 L 92 12 L 92 18 L 71 18 Z M 25 42 Q 50 19 75 42 L 75 85 L 25 85 Z","wood","ink",0.8f),
        EngravingShape("M 29 42 L 29 85","","gold",0.65f),
        EngravingShape("M 37.4 40 L 37.4 85","","gold",0.65f),
        EngravingShape("M 45.8 38 L 45.8 85","","gold",0.65f),
        EngravingShape("M 54.2 38 L 54.2 85","","gold",0.65f),
        EngravingShape("M 62.6 40 L 62.6 85","","gold",0.65f),
        EngravingShape("M 71 42 L 71 85","","gold",0.65f),
        EngravingShape("M 25 55 L 75 55 M 25 77 L 75 77 M 50 32 L 50 85","","ink",1.3f),
        EngravingShape("M 45.5 61 C 45.5 60.172 46.172 59.5 47 59.5 C 47.828 59.5 48.5 60.172 48.5 61 C 48.5 61.828 47.828 62.5 47 62.5 C 46.172 62.5 45.5 61.828 45.5 61 Z","gold","ink",0.65f)
    ),
    "camera" to listOf(
        EngravingShape("M 13 29 L 29 29 L 36 19 L 64 19 L 71 29 L 87 29 L 87 75 L 13 75 Z","wood","ink",0.8f),
        EngravingShape("M 18 35 L 82 35 L 82 69 L 18 69 Z","leather","ink",0.8f),
        EngravingShape("M 32 52 C 32 40.96 40.96 32 52 32 C 63.04 32 72 40.96 72 52 C 72 63.04 63.04 72 52 72 C 40.96 72 32 63.04 32 52 Z","gold","ink",0.65f),
        EngravingShape("M 37 52 C 37 43.72 43.72 37 52 37 C 60.28 37 67 43.72 67 52 C 67 60.28 60.28 67 52 67 C 43.72 67 37 60.28 37 52 Z","ink","ink",0.65f),
        EngravingShape("M 42 52 C 42 46.48 46.48 42 52 42 C 57.52 42 62 46.48 62 52 C 62 57.52 57.52 62 52 62 C 46.48 62 42 57.52 42 52 Z","sky","ink",0.65f),
        EngravingShape("M 44 48 C 44 45.792 45.792 44 48 44 C 50.208 44 52 45.792 52 48 C 52 50.208 50.208 52 48 52 C 45.792 52 44 50.208 44 48 Z","light","",0f),
        EngravingShape("M 21 38 L 34 38 L 34 44 L 21 44 Z","paper","ink",0.8f),
        EngravingShape("M 50 80 L 50 96 M 50 80 L 32 96 M 50 80 L 68 96","","wood",2.4f),
        EngravingShape("M 15 75 L 85 75 L 85 80 L 15 80 Z","gold","ink",0.8f)
    ),
    "horn" to listOf(
        EngravingShape("M 29 59 Q 18 45 25 34 Q 37 22 47 38 L 61 29 L 77 13 L 95 9 L 95 49 L 77 45 L 61 42 L 45 49 L 41 68 Z","gold","ink",0.8f),
        EngravingShape("M 77 13 Q 85 29 77 45 M 61 29 Q 67 36 61 42","","wood",1.4f),
        EngravingShape("M 89 29 C 89 17.408 91.24 8 94 8 C 96.76 8 99 17.408 99 29 C 99 40.592 96.76 50 94 50 C 91.24 50 89 40.592 89 29 Z","leather","ink",0.65f),
        EngravingShape("M 29 59 L 42 68 L 42 81 L 27 81 Z","wood","ink",0.8f),
        EngravingShape("M 10 79 L 60 79 L 66 91 L 4 91 Z","leather","ink",0.8f),
        EngravingShape("M 35 38 Q 31 43 36 49 M 81 18 L 90 13 M 84 40 L 91 45 M 13 86 L 57 86","","light",0.65f)
    ),
    "tea" to listOf(
        EngravingShape("M 16 38 L 67 38 Q 68 69 45 77 Q 22 69 16 38 Z","paper","ink",0.8f),
        EngravingShape("M 67 43 Q 93 36 89 54 Q 86 65 63 63","","gold",2.7f),
        EngravingShape("M 17 38 C 17 34.688 28.2 32 42 32 C 55.8 32 67 34.688 67 38 C 67 41.312 55.8 44 42 44 C 28.2 44 17 41.312 17 38 Z","gold","ink",0.65f),
        EngravingShape("M 21 38 C 21 36.344 30.408 35 42 35 C 53.592 35 63 36.344 63 38 C 63 39.656 53.592 41 42 41 C 30.408 41 21 39.656 21 38 Z","wood","ink",0.65f),
        EngravingShape("M 10 78 Q 43 86 85 77 Q 79 92 47 93 Q 15 91 10 78 Z","paper","ink",0.8f),
        EngravingShape("M 12 80 Q 45 88 81 80","","gold",1.2f),
        EngravingShape("M 32 26 Q 20 17 33 8 M 49 27 Q 62 17 47 6","","muted",0.65f),
        EngravingShape("M 26 48 Q 42 57 57 47 M 29 54 Q 42 62 54 53","","rose",0.65f)
    ),
    "desk" to listOf(
        EngravingShape("M 8 46 L 92 46 L 92 53 L 8 53 Z M 22 53 L 78 53 L 78 72 L 22 72 Z","wood","ink",0.8f),
        EngravingShape("M 15 53 L 20 53 L 18 96 L 12 96 Z M 80 53 L 85 53 L 88 96 L 82 96 Z","leather","ink",0.8f),
        EngravingShape("M 25 56 L 48 56 L 48 68 L 25 68 Z M 52 56 L 75 56 L 75 68 L 52 68 Z","sage","ink",0.8f),
        EngravingShape("M 33 62 C 33 61.062 34.344 60.3 36 60.3 C 37.656 60.3 39 61.062 39 62 C 39 62.938 37.656 63.7 36 63.7 C 34.344 63.7 33 62.938 33 62 Z","gold","ink",0.65f),
        EngravingShape("M 61 62 C 61 61.062 62.344 60.3 64 60.3 C 65.656 60.3 67 61.062 67 62 C 67 62.938 65.656 63.7 64 63.7 C 62.344 63.7 61 62.938 61 62 Z","gold","ink",0.65f),
        EngravingShape("M 29 26 L 72 22 L 77 44 L 34 46 Z","paper","ink",0.8f),
        EngravingShape("M 34 30 L 69 27 M 36 35 L 70 32 M 37 39 L 65 37","","muted",0.65f),
        EngravingShape("M 47 42 Q 63 17 80 5 Q 77 21 61 29 Z","light","gold",0.8f),
        EngravingShape("M 47 42 L 78 7","","ink",0.65f)
    ),
    "ledger" to listOf(
        EngravingShape("M 13 9 L 84 9 L 84 92 L 13 92 Z","leather","ink",0.8f),
        EngravingShape("M 18 12 L 80 12 L 80 87 L 18 87 Z","paper","ink",0.8f),
        EngravingShape("M 18 12 L 27 12 L 27 87 L 18 87 Z","gold","ink",0.8f),
        EngravingShape("M 31 20 L 75 20 L 75 30 L 31 30 Z","sage","ink",0.8f),
        EngravingShape("M 31 35 L 75 35","","muted",0.65f),
        EngravingShape("M 31 42 L 75 42","","muted",0.65f),
        EngravingShape("M 31 49 L 75 49","","muted",0.65f),
        EngravingShape("M 31 56 L 75 56","","muted",0.65f),
        EngravingShape("M 31 63 L 75 63","","muted",0.65f),
        EngravingShape("M 31 70 L 75 70","","muted",0.65f),
        EngravingShape("M 31 77 L 75 77","","muted",0.65f),
        EngravingShape("M 42 35 L 42 77 M 62 35 L 62 77","","gold",0.65f),
        EngravingShape("M 33 38 L 36 41 L 40 36 M 33 52 L 36 55 L 40 50 M 33 66 L 36 69 L 40 64","","leaf",1.1f)
    ),
    "paperFan" to listOf(
        EngravingShape("M 11 28 L 70 12 L 83 76 L 26 91 Z","shade","ink",0.8f),
        EngravingShape("M 25 17 L 81 17 L 81 86 L 25 86 Z","paper","ink",0.8f),
        EngravingShape("M 39 10 L 93 25 L 77 91 L 23 77 Z","light","ink",0.8f),
        EngravingShape("M 42 23 L 85 35","","muted",0.65f),
        EngravingShape("M 40 30 L 83 42","","muted",0.65f),
        EngravingShape("M 38 37 L 81 49","","muted",0.65f),
        EngravingShape("M 36 44 L 79 56","","muted",0.65f),
        EngravingShape("M 34 51 L 77 63","","muted",0.65f),
        EngravingShape("M 32 58 L 75 70","","muted",0.65f),
        EngravingShape("M 58 73 L 67 71 L 70 79 L 61 83 Z","rose","gold",0.6f)
    ),
    "specimen" to listOf(
        EngravingShape("M 11 7 L 89 7 L 89 93 L 11 93 Z","wood","ink",0.8f),
        EngravingShape("M 15 12 L 85 12 L 85 88 L 15 88 Z","paper","ink",0.8f),
        EngravingShape("M 49 78 Q 55 48 48 19 M 50 59 Q 27 46 20 33 M 51 49 Q 70 36 79 27","","leaf",1.4f),
        EngravingShape("M 48 40 Q 35 23 31 20 Q 27 36 48 40 Z M 51 49 Q 64 24 73 25 Q 73 42 51 49 Z M 50 59 Q 31 46 21 47 Q 26 63 50 59 Z M 51 66 Q 73 52 79 56 Q 69 72 51 66 Z","sage","leaf",0.6f),
        EngravingShape("M 40 80 L 60 80 L 60 84 L 40 84 Z","gold","",0f),
        EngravingShape("M 43 19 C 43 16.24 45.24 14 48 14 C 50.76 14 53 16.24 53 19 C 53 21.76 50.76 24 48 24 C 45.24 24 43 21.76 43 19 Z","rose","gold",0.65f)
    ),
    "magnifier" to listOf(
        EngravingShape("M 11 37 C 11 20.44 24.44 7 41 7 C 57.56 7 71 20.44 71 37 C 71 53.56 57.56 67 41 67 C 24.44 67 11 53.56 11 37 Z","light","ink",0.65f),
        EngravingShape("M 14 37 C 14 22.096 26.096 10 41 10 C 55.904 10 68 22.096 68 37 C 68 51.904 55.904 64 41 64 C 26.096 64 14 51.904 14 37 Z","","gold",2.6f),
        EngravingShape("M 60 58 L 67 53 L 95 84 L 85 94 Z","wood","ink",0.8f),
        EngravingShape("M 65 59 L 87 84","","gold",1.4f),
        EngravingShape("M 21 38 Q 21 20 42 16","","paper",1.8f),
        EngravingShape("M 30 43 Q 45 31 52 39 M 30 49 L 51 49","","muted",0.65f)
    ),
    "crest" to listOf(
        EngravingShape("M 20 14 L 80 14 L 80 57 Q 80 78 50 95 Q 20 78 20 57 Z","sage","ink",0.8f),
        EngravingShape("M 26 20 L 74 20 L 74 57 Q 74 73 50 87 Q 26 73 26 57 Z","","gold",1.3f),
        EngravingShape("M 50 77 Q 50 44 50 31 M 50 58 Q 38 44 32 43 M 50 50 Q 61 36 69 35","","leaf",1.2f),
        EngravingShape("M 50 50 Q 33 30 31 35 Q 29 48 50 50 Z M 50 58 Q 67 44 72 46 Q 69 60 50 58 Z","paper","gold",0.6f),
        EngravingShape("M 36 24 L 50 16 L 64 24 L 50 29 Z","gold","ink",0.8f),
        EngravingShape("M 46.5 31 C 46.5 29.068 48.068 27.5 50 27.5 C 51.932 27.5 53.5 29.068 53.5 31 C 53.5 32.932 51.932 34.5 50 34.5 C 48.068 34.5 46.5 32.932 46.5 31 Z","rose","ink",0.65f)
    ),
    "ruler" to listOf(
        EngravingShape("M 12 80 L 79 7 L 91 18 L 24 91 Z","gold","ink",0.8f),
        EngravingShape("M 18 74 L 23 79","","wood",0.65f),
        EngravingShape("M 24.2 67.3 L 29.2 72.3","","wood",0.65f),
        EngravingShape("M 30.4 60.6 L 35.4 65.6","","wood",0.65f),
        EngravingShape("M 36.6 53.9 L 41.6 58.9","","wood",0.65f),
        EngravingShape("M 42.8 47.2 L 47.8 52.2","","wood",0.65f),
        EngravingShape("M 49 40.5 L 54 45.5","","wood",0.65f),
        EngravingShape("M 55.2 33.8 L 60.2 38.8","","wood",0.65f),
        EngravingShape("M 61.4 27.1 L 66.4 32.1","","wood",0.65f),
        EngravingShape("M 67.6 20.4 L 72.6 25.4","","wood",0.65f),
        EngravingShape("M 73.8 13.7 L 78.8 18.7","","wood",0.65f),
        EngravingShape("M 24 91 L 91 18","","light",1.2f)
    ),
    "wax" to listOf(
        EngravingShape("M 16 53 C 16 35.888 30.784 22 49 22 C 67.216 22 82 35.888 82 53 C 82 70.112 67.216 84 49 84 C 30.784 84 16 70.112 16 53 Z","rose","ink",0.65f),
        EngravingShape("M 24 53 C 24 39.752 35.2 29 49 29 C 62.8 29 74 39.752 74 53 C 74 66.248 62.8 77 49 77 C 35.2 77 24 66.248 24 53 Z","","gold",1.1f),
        EngravingShape("M 49 75 Q 37 53 49 31 Q 62 54 49 75 Z","","gold",1.3f),
        EngravingShape("M 49 58 Q 29 52 30 43 Q 43 42 49 58 Z M 49 62 Q 66 44 72 49 Q 67 61 49 62 Z","gold","",0f),
        EngravingShape("M 40 79 L 31 91 L 47 86 L 57 94 L 58 80 Z","rose","gold",0.8f)
    ),
    "moon" to listOf(
        EngravingShape("M 68 7 C 21 1 4 44 25 74 C 46 102 86 90 94 65 C 69 79 42 62 43 35 Q 43 19 68 7 Z","flame","gold",0.6f),
        EngravingShape("M 18 22 L 21 29 L 28 32 L 21 35 L 18 42 L 15 35 L 8 32 L 15 29 Z M 79 23 L 82 30 L 89 33 L 82 36 L 79 43 L 76 36 L 69 33 L 76 30 Z","light","",0f)
    ),
    "sun" to listOf(
        EngravingShape("M 22 50 C 22 34.544 34.544 22 50 22 C 65.456 22 78 34.544 78 50 C 78 65.456 65.456 78 50 78 C 34.544 78 22 65.456 22 50 Z","flame","gold",1.2f),
        EngravingShape("M 50 84 L 50 95","","gold",1.5f),
        EngravingShape("M 67 79.445 L 72.5 88.971","","gold",1.5f),
        EngravingShape("M 79.445 67 L 88.971 72.5","","gold",1.5f),
        EngravingShape("M 84 50 L 95 50","","gold",1.5f),
        EngravingShape("M 79.445 33 L 88.971 27.5","","gold",1.5f),
        EngravingShape("M 67 20.555 L 72.5 11.029","","gold",1.5f),
        EngravingShape("M 50 16 L 50 5","","gold",1.5f),
        EngravingShape("M 33 20.555 L 27.5 11.029","","gold",1.5f),
        EngravingShape("M 20.555 33 L 11.029 27.5","","gold",1.5f),
        EngravingShape("M 16 50 L 5 50","","gold",1.5f),
        EngravingShape("M 20.555 67 L 11.029 72.5","","gold",1.5f),
        EngravingShape("M 33 79.445 L 27.5 88.971","","gold",1.5f),
        EngravingShape("M 29 50 C 29 38.408 38.408 29 50 29 C 61.592 29 71 38.408 71 50 C 71 61.592 61.592 71 50 71 C 38.408 71 29 61.592 29 50 Z","light","",0f)
    ),
    "shelf" to listOf(
        EngravingShape("M 8 7 L 92 7 L 92 96 L 8 96 Z","wood","ink",0.8f),
        EngravingShape("M 14 12 L 86 12 L 86 90 L 14 90 Z","shade","ink",0.8f),
        EngravingShape("M 14 47 L 86 47 L 86 52 L 14 52 Z M 14 88 L 86 88 L 86 93 L 14 93 Z","gold","ink",0.8f),
        EngravingShape("M 16 16 L 26 16 L 26 46 L 16 46 Z","sage","ink",0.8f),
        EngravingShape("M 18 40 L 24 40","","gold",0.9f),
        EngravingShape("M 29.5 19 L 39.5 19 L 39.5 46 L 29.5 46 Z","leather","ink",0.8f),
        EngravingShape("M 31.5 40 L 37.5 40","","gold",0.9f),
        EngravingShape("M 43 22 L 53 22 L 53 46 L 43 46 Z","sky","ink",0.8f),
        EngravingShape("M 45 40 L 51 40","","gold",0.9f),
        EngravingShape("M 56.5 16 L 66.5 16 L 66.5 46 L 56.5 46 Z","rose","ink",0.8f),
        EngravingShape("M 58.5 40 L 64.5 40","","gold",0.9f),
        EngravingShape("M 70 19 L 80 19 L 80 46 L 70 46 Z","paper","ink",0.8f),
        EngravingShape("M 72 40 L 78 40","","gold",0.9f),
        EngravingShape("M 16 63 L 26 63 L 26 87 L 16 87 Z","sage","ink",0.8f),
        EngravingShape("M 18 81 L 24 81","","gold",0.9f),
        EngravingShape("M 29.5 57 L 39.5 57 L 39.5 87 L 29.5 87 Z","leather","ink",0.8f),
        EngravingShape("M 31.5 81 L 37.5 81","","gold",0.9f),
        EngravingShape("M 43 60 L 53 60 L 53 87 L 43 87 Z","sky","ink",0.8f),
        EngravingShape("M 45 81 L 51 81","","gold",0.9f),
        EngravingShape("M 56.5 63 L 66.5 63 L 66.5 87 L 56.5 87 Z","rose","ink",0.8f),
        EngravingShape("M 58.5 81 L 64.5 81","","gold",0.9f),
        EngravingShape("M 70 57 L 80 57 L 80 87 L 70 87 Z","paper","ink",0.8f),
        EngravingShape("M 72 81 L 78 81","","gold",0.9f)
    ),
    "folio" to listOf(
        EngravingShape("M 13 20 L 45 12 L 85 17 L 88 83 L 51 91 L 12 85 Z","wood","ink",0.8f),
        EngravingShape("M 15 17 L 50 14 L 83 17 L 83 78 L 50 84 L 15 79 Z","paper","ink",0.8f),
        EngravingShape("M 50 14 L 50 84","","muted",0.65f),
        EngravingShape("M 22 24 L 42 24 L 42 43 L 22 43 Z M 58 25 L 75 25 L 75 43 L 58 43 Z","sky","gold",0.5f),
        EngravingShape("M 23 42 L 30 32 L 36 38 L 41 31 L 42 43 Z M 58 43 L 65 33 L 70 38 L 75 30 L 75 43 Z","sage","",0f),
        EngravingShape("M 22 50 L 43 50 M 22 57 L 40 57 M 22 65 L 43 65 M 58 50 L 75 50 M 58 57 L 73 57 M 58 65 L 75 65","","muted",0.65f)
    ),
    "letterBox" to listOf(
        EngravingShape("M 15 37 L 84 37 L 84 90 L 15 90 Z","leather","ink",0.8f),
        EngravingShape("M 15 37 Q 17 8 50 8 Q 83 8 84 37 Z","wood","ink",0.8f),
        EngravingShape("M 23 40 L 77 40 L 77 83 L 23 83 Z","paper","ink",0.8f),
        EngravingShape("M 24 40 L 50 61 L 76 40 M 24 83 L 42 64 M 76 83 L 58 64","","muted",0.65f),
        EngravingShape("M 40 25 L 60 25 L 60 29 L 40 29 Z","ink","ink",0.8f),
        EngravingShape("M 45 64 C 45 61.24 47.24 59 50 59 C 52.76 59 55 61.24 55 64 C 55 66.76 52.76 69 50 69 C 47.24 69 45 66.76 45 64 Z","rose","gold",0.65f),
        EngravingShape("M 13 90 L 86 90","","gold",1.4f)
    ),
    "harvest" to listOf(
        EngravingShape("M 8 57 Q 49 45 92 57 L 82 88 Q 50 98 18 88 Z","wood","ink",0.8f),
        EngravingShape("M 17 56 Q 15 10 50 7 Q 85 10 83 56","","gold",2f),
        EngravingShape("M 16 57 Q 20 76 24 90","","gold",0.65f),
        EngravingShape("M 26 57 Q 29 76 32 90","","gold",0.65f),
        EngravingShape("M 36 57 Q 38 76 40 90","","gold",0.65f),
        EngravingShape("M 46 57 Q 47 76 48 90","","gold",0.65f),
        EngravingShape("M 56 57 Q 56 76 56 90","","gold",0.65f),
        EngravingShape("M 66 57 Q 65 76 64 90","","gold",0.65f),
        EngravingShape("M 76 57 Q 74 76 72 90","","gold",0.65f),
        EngravingShape("M 13 65 Q 50 76 87 65 M 16 75 Q 50 86 84 75 M 18 84 Q 50 93 82 84","","gold",0.65f),
        EngravingShape("M 31 56 Q 25 33 16 20 M 43 53 Q 40 20 40 9 M 54 52 Q 69 21 82 15 M 68 53 Q 85 38 93 28","","leaf",1.3f),
        EngravingShape("M 28 43 Q 11 40 12 30 Q 25 29 28 43 Z M 41 31 Q 51 18 55 20 Q 55 32 41 31 Z M 61 39 Q 76 32 78 37 Q 74 47 61 39 Z M 76 46 Q 93 41 95 47 Q 87 53 76 46 Z","sage","leaf",0.5f)
    )
)
private val engravingAtmosphere = mapOf(
    "d" to listOf(
        EngravingShape("M 65 190 L 65 64 Q 65 47 81 47 L 559 47 Q 575 47 575 64 L 575 190","","muted",0.7f),
        EngravingShape("M 80 189 L 80 72 Q 80 62 91 62 L 549 62 Q 560 62 560 72 L 560 189","","gold",0.55f),
        EngravingShape("M 53 192 L 587 192 M 47 199 L 593 199 M 89 201 L 55 226 M 218 201 L 207 228 M 421 201 L 432 228 M 550 201 L 585 226","","muted",0.55f)
    ),
    "a" to listOf(
        EngravingShape("M 48 193 L 48 43 Q 48 35 58 35 L 582 35 Q 592 35 592 43 L 592 193","","muted",0.8f),
        EngravingShape("M 66 188 L 66 51 L 574 51 L 574 188 M 66 111 L 574 111 M 66 176 L 574 176 M 237 51 L 237 188 M 405 51 L 405 188","","muted",0.8f),
        EngravingShape("M 79 57 L 93 57 L 93 106 L 79 106 Z M 98 67 L 114 67 L 114 106 L 98 106 Z M 121 59 L 132 59 L 132 106 L 121 106 Z M 510 61 L 525 61 L 525 106 L 510 106 Z M 531 55 L 545 55 L 545 106 L 531 106 Z M 550 71 L 565 71 L 565 106 L 550 106 Z","sage","muted",0.5f),
        EngravingShape("M 83 124 L 102 124 L 102 171 L 83 171 Z M 109 118 L 119 118 L 119 171 L 109 171 Z M 523 122 L 538 122 L 538 171 L 523 171 Z M 544 128 L 562 128 L 562 171 L 544 171 Z","paper","muted",0.5f)
    ),
    "w" to listOf(
        EngravingShape("M 186 180 L 186 78 Q 186 25 320 25 Q 454 25 454 78 L 454 180 Z","sky","muted",0.85f),
        EngravingShape("M 197 176 L 197 81 Q 197 36 320 36 Q 443 36 443 81 L 443 176 M 320 36 L 320 176 M 197 101 L 443 101 M 183 182 L 457 182","","gold",0.8f),
        EngravingShape("M 201 154 Q 250 121 293 150 Q 348 113 439 150 L 439 174 L 201 174 Z","sage","",0f),
        EngravingShape("M 203 163 Q 271 148 319 166 Q 370 147 437 162","","muted",0.6f),
        EngravingShape("M 173 187 L 467 187 L 475 192 L 165 192 Z","shade","muted",0.7f)
    ),
    "g" to listOf(
        EngravingShape("M 35 207 Q 53 147 43 86 M 43 113 Q 18 99 24 84 Q 42 89 43 113 Z M 45 130 Q 73 110 81 120 Q 70 139 45 130 Z M 44 160 Q 17 142 22 129 Q 43 134 44 160 Z M 39 179 Q 65 161 70 169 Q 61 187 39 179 Z","sage","leaf",0.7f),
        EngravingShape("M 603 207 Q 579 152 595 86 M 590 112 Q 615 98 618 85 Q 592 88 590 112 Z M 589 137 Q 564 116 554 126 Q 568 143 589 137 Z M 591 160 Q 617 141 620 150 Q 616 170 591 160 Z M 600 182 Q 574 169 566 176 Q 577 191 600 182 Z","sage","leaf",0.7f),
        EngravingShape("M 62 205 Q 130 171 213 192 Q 291 157 371 194 Q 473 168 578 205","","leaf",0.7f)
    ),
    "l" to listOf(
        EngravingShape("M 42 167 Q 103 122 164 146 Q 227 91 312 129 Q 388 100 452 138 Q 533 114 596 163","","muted",0.65f),
        EngravingShape("M 56 178 Q 130 147 186 175 M 465 170 Q 522 147 589 178","","leaf",0.65f),
        EngravingShape("M 80 171 L 80 154 L 94 143 L 109 154 L 109 171 Z M 106 171 L 106 160 L 117 151 L 129 160 L 129 171 Z","paper","muted",0.6f),
        EngravingShape("M 92 157 L 97 157 L 97 163 L 92 163 Z M 112 163 L 118 163 L 118 168 L 112 168 Z","flame","",0f),
        EngravingShape("M 530 169 L 530 139 Q 515 135 520 120 Q 528 108 540 120 Q 554 136 535 139 L 535 169 M 562 171 L 562 152 Q 548 144 558 131 Q 571 124 579 140 Q 580 153 567 153 L 567 171","sage","leaf",0.6f)
    )
)
private val engravingBackdrops = mapOf(
    "d" to listOf(
        EngravingShape("M 70 221 Q 320 180 570 221 Q 606 231 566 246 Q 320 264 74 246 Q 32 235 70 221 Z","shade","",0f),
        EngravingShape("M 95 236 Q 265 224 454 236 M 163 247 Q 348 235 555 246 M 77 222 Q 142 216 208 223 M 410 220 Q 489 216 565 226","","muted",0.65f)
    ),
    "a" to listOf(
        EngravingShape("M 63 218 Q 325 194 578 218 Q 607 231 577 247 Q 322 263 63 247 Q 34 232 63 218 Z","shade","",0f),
        EngravingShape("M 88 230 L 554 230 M 126 242 L 521 242 M 178 249 L 464 249","","muted",0.65f)
    ),
    "w" to listOf(
        EngravingShape("M 61 221 Q 322 191 580 221 Q 610 232 576 249 Q 320 262 62 249 Q 30 234 61 221 Z","shade","",0f),
        EngravingShape("M 75 215 Q 319 206 565 215","","gold",1.1f)
    ),
    "g" to listOf(
        EngravingShape("M 52 222 Q 121 205 193 218 Q 262 203 335 218 Q 417 203 494 218 Q 550 205 593 225 Q 572 251 320 253 Q 77 252 52 222 Z","shade","",0f),
        EngravingShape("M 75 238 Q 86 225 92 236 M 93 239 Q 108 224 110 238 M 480 241 Q 491 225 497 240 M 509 241 Q 520 225 527 241 M 212 246 Q 224 232 230 244","","leaf",0.8f)
    ),
    "l" to listOf(
        EngravingShape("M 36 195 Q 111 126 196 163 Q 269 95 356 162 Q 443 100 604 194 L 604 216 Q 322 256 36 216 Z","sky","",0f),
        EngravingShape("M 39 207 Q 126 177 195 199 Q 274 167 347 200 Q 443 160 602 203 L 600 223 Q 324 261 40 224 Z","sage","",0f),
        EngravingShape("M 39 221 Q 145 210 224 231 Q 323 209 403 231 Q 504 203 600 223 Q 574 251 320 255 Q 83 250 39 221 Z","shade","",0f),
        EngravingShape("M 67 229 Q 124 221 193 231 M 425 236 Q 484 225 565 234","","muted",0.65f)
    )
)
private val engravingScenes = mapOf(
    1 to EngravingScene("d",listOf(EngravingPlacement("letter",62f,65f,222f,171f), EngravingPlacement("inkwell",396f,108f,115f,116f), EngravingPlacement("quill",262f,20f,211f,201f), EngravingPlacement("flowers",510f,109f,75f,132f))),
    2 to EngravingScene("d",listOf(EngravingPlacement("openBook",91f,25f,442f,236f), EngravingPlacement("spectacles",415f,150f,133f,86f), EngravingPlacement("fern",38f,97f,91f,148f))),
    3 to EngravingScene("d",listOf(EngravingPlacement("paperFan",78f,36f,255f,212f), EngravingPlacement("scroll",298f,47f,183f,198f), EngravingPlacement("quill",458f,45f,106f,168f))),
    4 to EngravingScene("d",listOf(EngravingPlacement("letter",55f,53f,232f,156f), EngravingPlacement("letter",341f,74f,241f,165f), EngravingPlacement("wax",256f,110f,119f,104f))),
    5 to EngravingScene("w",listOf(EngravingPlacement("lantern",248f,20f,156f,220f), EngravingPlacement("horn",61f,86f,184f,151f), EngravingPlacement("moon",454f,20f,105f,111f), EngravingPlacement("fern",462f,123f,109f,127f))),
    6 to EngravingScene("g",listOf(EngravingPlacement("camera",222f,13f,205f,231f), EngravingPlacement("specimen",72f,63f,133f,158f), EngravingPlacement("flowers",456f,74f,114f,171f))),
    7 to EngravingScene("d",listOf(EngravingPlacement("paperFan",73f,37f,276f,207f), EngravingPlacement("magnifier",339f,48f,206f,184f), EngravingPlacement("quill",492f,35f,86f,131f))),
    8 to EngravingScene("a",listOf(EngravingPlacement("chest",65f,37f,228f,203f), EngravingPlacement("books",290f,77f,237f,164f), EngravingPlacement("letter",445f,38f,111f,82f))),
    9 to EngravingScene("w",listOf(EngravingPlacement("window",429f,5f,164f,201f), EngravingPlacement("openBook",68f,41f,355f,222f), EngravingPlacement("candle",418f,100f,103f,148f))),
    10 to EngravingScene("a",listOf(EngravingPlacement("ledger",78f,25f,187f,218f), EngravingPlacement("letterBox",300f,38f,185f,206f), EngravingPlacement("letter",480f,136f,116f,88f))),
    11 to EngravingScene("d",listOf(EngravingPlacement("folio",74f,39f,264f,197f), EngravingPlacement("magnifier",355f,52f,163f,172f), EngravingPlacement("fern",503f,106f,84f,132f))),
    12 to EngravingScene("d",listOf(EngravingPlacement("letterBox",210f,21f,212f,215f), EngravingPlacement("paperFan",52f,105f,160f,130f), EngravingPlacement("flowers",447f,87f,129f,151f))),
    13 to EngravingScene("l",listOf(EngravingPlacement("bridge",204f,77f,271f,156f), EngravingPlacement("letter",40f,53f,206f,143f), EngravingPlacement("wax",473f,132f,101f,92f))),
    14 to EngravingScene("d",listOf(EngravingPlacement("desk",174f,19f,291f,222f), EngravingPlacement("books",45f,130f,145f,101f), EngravingPlacement("vase",475f,72f,98f,162f))),
    15 to EngravingScene("d",listOf(EngravingPlacement("paperFan",80f,15f,298f,227f), EngravingPlacement("inkwell",429f,112f,126f,131f), EngravingPlacement("quill",351f,18f,172f,185f))),
    16 to EngravingScene("d",listOf(EngravingPlacement("letter",87f,57f,238f,166f), EngravingPlacement("quill",283f,19f,206f,212f), EngravingPlacement("candle",478f,74f,101f,170f))),
    17 to EngravingScene("d",listOf(EngravingPlacement("ledger",113f,14f,227f,235f), EngravingPlacement("spectacles",329f,111f,193f,109f), EngravingPlacement("ruler",478f,43f,96f,189f))),
    18 to EngravingScene("g",listOf(EngravingPlacement("scroll",77f,13f,205f,230f), EngravingPlacement("fern",299f,9f,116f,230f), EngravingPlacement("paperFan",414f,80f,144f,164f))),
    19 to EngravingScene("d",listOf(EngravingPlacement("letter",99f,59f,247f,179f), EngravingPlacement("wax",341f,129f,108f,113f), EngravingPlacement("letterBox",462f,29f,137f,213f))),
    20 to EngravingScene("g",listOf(EngravingPlacement("letter",76f,61f,204f,153f), EngravingPlacement("paperFan",301f,44f,204f,193f), EngravingPlacement("flowers",501f,44f,80f,190f))),
    21 to EngravingScene("w",listOf(EngravingPlacement("cottage",39f,66f,214f,160f), EngravingPlacement("openBook",250f,57f,300f,191f), EngravingPlacement("candle",538f,78f,67f,155f))),
    22 to EngravingScene("a",listOf(EngravingPlacement("shelf",75f,6f,187f,237f), EngravingPlacement("books",286f,86f,213f,160f), EngravingPlacement("tea",473f,116f,116f,118f))),
    23 to EngravingScene("a",listOf(EngravingPlacement("chest",97f,63f,230f,178f), EngravingPlacement("folio",333f,25f,198f,214f), EngravingPlacement("key",483f,25f,88f,104f))),
    24 to EngravingScene("d",listOf(EngravingPlacement("boundBook",189f,4f,244f,248f), EngravingPlacement("magnifier",430f,97f,151f,147f), EngravingPlacement("flowers",50f,77f,107f,156f))),
    25 to EngravingScene("w",listOf(EngravingPlacement("window",76f,9f,185f,215f), EngravingPlacement("openBook",260f,48f,322f,200f), EngravingPlacement("tea",33f,143f,110f,100f))),
    26 to EngravingScene("d",listOf(EngravingPlacement("folio",54f,20f,252f,224f), EngravingPlacement("scroll",319f,47f,163f,198f), EngravingPlacement("magnifier",470f,120f,103f,119f))),
    27 to EngravingScene("d",listOf(EngravingPlacement("openBook",68f,34f,490f,222f), EngravingPlacement("quill",35f,15f,99f,150f), EngravingPlacement("quill",505f,15f,99f,150f))),
    28 to EngravingScene("g",listOf(EngravingPlacement("boundBook",89f,15f,189f,229f), EngravingPlacement("paperFan",298f,30f,219f,207f), EngravingPlacement("fern",520f,78f,67f,167f))),
    29 to EngravingScene("w",listOf(EngravingPlacement("spectacles",73f,84f,221f,142f), EngravingPlacement("candle",310f,20f,133f,219f), EngravingPlacement("ruler",480f,52f,92f,187f))),
    30 to EngravingScene("l",listOf(EngravingPlacement("globe",204f,10f,217f,224f), EngravingPlacement("map",36f,87f,230f,150f), EngravingPlacement("compass",445f,90f,135f,151f))),
    31 to EngravingScene("g",listOf(EngravingPlacement("map",73f,35f,264f,202f), EngravingPlacement("globe",365f,14f,190f,230f), EngravingPlacement("flowers",521f,113f,72f,121f))),
    32 to EngravingScene("l",listOf(EngravingPlacement("map",54f,42f,260f,188f), EngravingPlacement("compass",330f,14f,211f,226f), EngravingPlacement("letter",460f,131f,140f,99f))),
    33 to EngravingScene("a",listOf(EngravingPlacement("boundBook",96f,11f,210f,233f), EngravingPlacement("cabinet",330f,10f,215f,233f), EngravingPlacement("key",491f,133f,104f,105f))),
    34 to EngravingScene("a",listOf(EngravingPlacement("cabinet",72f,2f,224f,247f), EngravingPlacement("chest",338f,49f,229f,197f), EngravingPlacement("hourglass",512f,81f,87f,164f))),
    35 to EngravingScene("d",listOf(EngravingPlacement("horn",81f,31f,241f,211f), EngravingPlacement("quill",325f,24f,167f,209f), EngravingPlacement("bell",501f,96f,105f,144f))),
    36 to EngravingScene("g",listOf(EngravingPlacement("scroll",64f,19f,210f,221f), EngravingPlacement("flowers",300f,19f,157f,220f), EngravingPlacement("boundBook",474f,50f,114f,190f))),
    37 to EngravingScene("d",listOf(EngravingPlacement("openBook",83f,30f,363f,215f), EngravingPlacement("wax",452f,83f,126f,126f), EngravingPlacement("quill",469f,20f,101f,112f))),
    38 to EngravingScene("g",listOf(EngravingPlacement("specimen",203f,9f,204f,231f), EngravingPlacement("fern",44f,20f,137f,223f), EngravingPlacement("quill",443f,9f,156f,216f))),
    39 to EngravingScene("g",listOf(EngravingPlacement("tree",210f,4f,220f,238f), EngravingPlacement("specimen",54f,58f,137f,179f), EngravingPlacement("flowers",454f,43f,137f,194f))),
    40 to EngravingScene("a",listOf(EngravingPlacement("scroll",74f,18f,215f,224f), EngravingPlacement("hourglass",310f,14f,167f,228f), EngravingPlacement("books",476f,113f,129f,129f))),
    41 to EngravingScene("l",listOf(EngravingPlacement("folio",61f,38f,242f,207f), EngravingPlacement("cottage",329f,67f,232f,173f), EngravingPlacement("fern",523f,98f,84f,146f))),
    42 to EngravingScene("d",listOf(EngravingPlacement("paperFan",90f,30f,265f,214f), EngravingPlacement("specimen",380f,43f,177f,197f), EngravingPlacement("flowers",516f,101f,83f,135f))),
    43 to EngravingScene("d",listOf(EngravingPlacement("hourglass",96f,10f,176f,233f), EngravingPlacement("folio",291f,30f,245f,212f), EngravingPlacement("inkwell",493f,143f,92f,100f))),
    44 to EngravingScene("g",listOf(EngravingPlacement("calendar",88f,21f,235f,220f), EngravingPlacement("flowers",355f,25f,154f,216f), EngravingPlacement("tea",505f,139f,100f,103f))),
    45 to EngravingScene("g",listOf(EngravingPlacement("ledger",83f,17f,199f,227f), EngravingPlacement("tree",314f,6f,221f,235f), EngravingPlacement("fern",529f,86f,77f,156f))),
    46 to EngravingScene("w",listOf(EngravingPlacement("calendar",91f,18f,213f,226f), EngravingPlacement("clock",343f,6f,159f,238f), EngravingPlacement("tea",493f,142f,111f,102f))),
    47 to EngravingScene("a",listOf(EngravingPlacement("shelf",187f,3f,244f,243f), EngravingPlacement("boundBook",34f,68f,125f,173f), EngravingPlacement("harvest",461f,94f,152f,148f))),
    48 to EngravingScene("d",listOf(EngravingPlacement("boundBook",85f,11f,205f,232f), EngravingPlacement("wax",302f,108f,123f,127f), EngravingPlacement("vase",446f,45f,131f,195f))),
    49 to EngravingScene("d",listOf(EngravingPlacement("paperFan",92f,18f,286f,222f), EngravingPlacement("quill",387f,20f,169f,211f), EngravingPlacement("inkwell",514f,142f,89f,102f))),
    50 to EngravingScene("a",listOf(EngravingPlacement("books",67f,69f,256f,175f), EngravingPlacement("ledger",350f,7f,198f,237f), EngravingPlacement("hourglass",516f,30f,85f,150f))),
    51 to EngravingScene("a",listOf(EngravingPlacement("ledger",69f,12f,196f,230f), EngravingPlacement("clock",302f,0f,174f,242f), EngravingPlacement("letterBox",479f,92f,125f,151f))),
    52 to EngravingScene("l",listOf(EngravingPlacement("gate",215f,20f,206f,221f), EngravingPlacement("cottage",44f,66f,184f,168f), EngravingPlacement("flowers",456f,31f,134f,205f))),
    53 to EngravingScene("g",listOf(EngravingPlacement("globe",110f,11f,202f,232f), EngravingPlacement("openBook",307f,80f,288f,157f), EngravingPlacement("fern",39f,85f,90f,154f))),
    54 to EngravingScene("l",listOf(EngravingPlacement("map",76f,16f,345f,221f), EngravingPlacement("compass",426f,39f,164f,200f), EngravingPlacement("flowers",44f,110f,68f,130f))),
    55 to EngravingScene("g",listOf(EngravingPlacement("harvest",226f,17f,200f,224f), EngravingPlacement("specimen",69f,43f,148f,199f), EngravingPlacement("vase",463f,40f,129f,201f))),
    56 to EngravingScene("l",listOf(EngravingPlacement("bridge",202f,62f,282f,175f), EngravingPlacement("letter",47f,57f,195f,132f), EngravingPlacement("key",487f,68f,119f,138f))),
    57 to EngravingScene("d",listOf(EngravingPlacement("crest",198f,4f,238f,239f), EngravingPlacement("boundBook",54f,74f,141f,166f), EngravingPlacement("quill",475f,12f,123f,218f))),
    58 to EngravingScene("l",listOf(EngravingPlacement("cottage",89f,57f,245f,184f), EngravingPlacement("gate",353f,39f,148f,203f), EngravingPlacement("tree",511f,15f,103f,220f))),
    59 to EngravingScene("d",listOf(EngravingPlacement("desk",208f,12f,269f,231f), EngravingPlacement("key",42f,64f,145f,153f), EngravingPlacement("clock",499f,23f,105f,211f))),
    60 to EngravingScene("w",listOf(EngravingPlacement("sun",68f,27f,156f,157f), EngravingPlacement("window",239f,8f,166f,236f), EngravingPlacement("moon",433f,32f,155f,172f))),
    61 to EngravingScene("d",listOf(EngravingPlacement("globe",75f,8f,192f,235f), EngravingPlacement("letter",298f,62f,242f,175f), EngravingPlacement("quill",486f,17f,119f,204f))),
    62 to EngravingScene("a",listOf(EngravingPlacement("cabinet",77f,8f,206f,236f), EngravingPlacement("shelf",321f,9f,213f,234f), EngravingPlacement("key",524f,120f,81f,118f))),
    63 to EngravingScene("d",listOf(EngravingPlacement("lock",211f,8f,216f,234f), EngravingPlacement("key",53f,54f,167f,161f), EngravingPlacement("letter",431f,94f,177f,145f))),
    64 to EngravingScene("a",listOf(EngravingPlacement("chest",204f,34f,258f,207f), EngravingPlacement("wax",61f,81f,135f,150f), EngravingPlacement("boundBook",478f,38f,120f,203f))),
    65 to EngravingScene("w",listOf(EngravingPlacement("bell",75f,35f,178f,206f), EngravingPlacement("calendar",267f,14f,209f,226f), EngravingPlacement("lantern",494f,40f,108f,199f))),
    66 to EngravingScene("d",listOf(EngravingPlacement("spectacles",66f,72f,237f,143f), EngravingPlacement("openBook",288f,46f,278f,193f), EngravingPlacement("candle",539f,66f,67f,174f))),
    67 to EngravingScene("d",listOf(EngravingPlacement("openBook",70f,31f,351f,212f), EngravingPlacement("compass",444f,43f,151f,193f), EngravingPlacement("flowers",32f,89f,70f,152f))),
    68 to EngravingScene("d",listOf(EngravingPlacement("folio",71f,18f,279f,226f), EngravingPlacement("inkwell",386f,111f,135f,132f), EngravingPlacement("quill",504f,15f,96f,174f))),
    69 to EngravingScene("d",listOf(EngravingPlacement("letter",80f,53f,223f,175f), EngravingPlacement("openBook",306f,54f,277f,184f), EngravingPlacement("fern",548f,30f,68f,160f))),
    70 to EngravingScene("g",listOf(EngravingPlacement("boundBook",92f,12f,202f,231f), EngravingPlacement("flowers",340f,15f,169f,224f), EngravingPlacement("inkwell",513f,128f,90f,110f))),
    71 to EngravingScene("d",listOf(EngravingPlacement("paperFan",100f,10f,293f,236f), EngravingPlacement("inkwell",399f,119f,115f,124f), EngravingPlacement("quill",502f,23f,101f,191f))),
    72 to EngravingScene("a",listOf(EngravingPlacement("ledger",75f,8f,202f,234f), EngravingPlacement("books",316f,90f,255f,153f), EngravingPlacement("calendar",523f,14f,88f,128f))),
    73 to EngravingScene("d",listOf(EngravingPlacement("paperFan",89f,30f,260f,212f), EngravingPlacement("wax",370f,110f,118f,121f), EngravingPlacement("quill",490f,16f,114f,217f))),
    74 to EngravingScene("d",listOf(EngravingPlacement("openBook",86f,18f,385f,228f), EngravingPlacement("magnifier",464f,68f,135f,163f), EngravingPlacement("fern",35f,82f,76f,162f))),
    75 to EngravingScene("g",listOf(EngravingPlacement("boundBook",77f,15f,223f,230f), EngravingPlacement("specimen",322f,33f,189f,208f), EngravingPlacement("flowers",535f,78f,73f,165f))),
    76 to EngravingScene("a",listOf(EngravingPlacement("ledger",92f,12f,231f,232f), EngravingPlacement("quill",344f,16f,175f,214f), EngravingPlacement("wax",495f,124f,111f,119f))),
    77 to EngravingScene("g",listOf(EngravingPlacement("scroll",78f,26f,203f,217f), EngravingPlacement("tree",312f,8f,213f,230f), EngravingPlacement("flowers",535f,96f,80f,145f))),
    78 to EngravingScene("d",listOf(EngravingPlacement("scroll",73f,20f,207f,222f), EngravingPlacement("magnifier",306f,40f,196f,196f), EngravingPlacement("quill",520f,30f,81f,174f))),
    79 to EngravingScene("d",listOf(EngravingPlacement("boundBook",88f,17f,220f,227f), EngravingPlacement("letter",330f,76f,250f,163f), EngravingPlacement("wax",497f,28f,101f,104f))),
    80 to EngravingScene("a",listOf(EngravingPlacement("chest",86f,39f,232f,201f), EngravingPlacement("books",331f,66f,231f,177f), EngravingPlacement("lock",526f,19f,77f,140f))),
    81 to EngravingScene("a",listOf(EngravingPlacement("boundBook",87f,13f,204f,229f), EngravingPlacement("specimen",326f,13f,205f,231f), EngravingPlacement("key",520f,118f,86f,120f))),
    82 to EngravingScene("a",listOf(EngravingPlacement("cabinet",75f,7f,223f,237f), EngravingPlacement("lock",324f,27f,171f,214f), EngravingPlacement("scroll",511f,67f,97f,174f))),
    83 to EngravingScene("g",listOf(EngravingPlacement("specimen",86f,13f,219f,229f), EngravingPlacement("books",350f,80f,230f,164f))),
    84 to EngravingScene("d",listOf(EngravingPlacement("folio",88f,22f,265f,219f), EngravingPlacement("letter",366f,71f,210f,167f), EngravingPlacement("wax",491f,9f,109f,108f))),
    85 to EngravingScene("l",listOf(EngravingPlacement("gate",218f,17f,212f,227f), EngravingPlacement("books",35f,105f,164f,139f), EngravingPlacement("tree",470f,17f,137f,221f))),
    86 to EngravingScene("d",listOf(EngravingPlacement("folio",91f,29f,283f,210f), EngravingPlacement("specimen",365f,10f,177f,232f), EngravingPlacement("quill",529f,19f,75f,181f))),
    87 to EngravingScene("d",listOf(EngravingPlacement("books",58f,54f,253f,190f), EngravingPlacement("letter",336f,52f,239f,185f), EngravingPlacement("wax",450f,8f,125f,102f))),
    88 to EngravingScene("d",listOf(EngravingPlacement("chest",65f,50f,260f,194f),EngravingPlacement("letter",330f,71f,251f,168f),EngravingPlacement("key",497f,12f,101f,110f))),
    89 to EngravingScene("d",listOf(EngravingPlacement("bookIndex",65f,7f,250f,237f),EngravingPlacement("spectacles",330f,94f,245f,123f),EngravingPlacement("quill",522f,10f,84f,177f))),
    90 to EngravingScene("d",listOf(EngravingPlacement("quotationSlip",76f,28f,272f,216f),EngravingPlacement("magnifier",368f,37f,190f,190f),EngravingPlacement("inkwell",538f,153f,76f,88f))),
    91 to EngravingScene("g",listOf(EngravingPlacement("botanicalTwin",83f,10f,256f,231f),EngravingPlacement("openBook",352f,58f,244f,184f))),
    92 to EngravingScene("d",listOf(EngravingPlacement("botanicalTwin",366f,11f,222f,231f),EngravingPlacement("quotationSlip",66f,44f,272f,190f),EngravingPlacement("wax",243f,131f,102f,102f))),
    93 to EngravingScene("d",listOf(EngravingPlacement("balance",203f,12f,244f,232f),EngravingPlacement("boundBook",30f,91f,173f,150f),EngravingPlacement("scroll",478f,51f,125f,190f))),
    94 to EngravingScene("d",listOf(EngravingPlacement("balance",70f,15f,216f,224f),EngravingPlacement("quotationSlip",330f,42f,265f,194f))),
    95 to EngravingScene("w",listOf(EngravingPlacement("rootChart",82f,6f,231f,239f),EngravingPlacement("scroll",357f,27f,180f,213f),EngravingPlacement("fern",523f,41f,86f,193f))),
    96 to EngravingScene("d",listOf(EngravingPlacement("rootChart",344f,8f,220f,233f),EngravingPlacement("openBook",56f,64f,266f,177f),EngravingPlacement("quill",570f,10f,54f,170f))),
    97 to EngravingScene("d",listOf(EngravingPlacement("quotationSlip",52f,24f,290f,220f),EngravingPlacement("quill",370f,9f,132f,218f),EngravingPlacement("inkwell",488f,150f,105f,94f))),
    98 to EngravingScene("d",listOf(EngravingPlacement("quotationSlip",203f,19f,283f,220f),EngravingPlacement("spectacles",28f,119f,187f,96f),EngravingPlacement("flowers",505f,26f,112f,206f))),
    99 to EngravingScene("g",listOf(EngravingPlacement("botanicalTwin",187f,7f,261f,237f),EngravingPlacement("rootChart",32f,63f,154f,176f),EngravingPlacement("bookIndex",464f,34f,137f,206f))),
    100 to EngravingScene("d",listOf(EngravingPlacement("botanicalTwin",383f,4f,213f,238f),EngravingPlacement("bookIndex",69f,25f,230f,214f),EngravingPlacement("bookmarkRibbon",270f,55f,73f,171f))),
    101 to EngravingScene("a",listOf(EngravingPlacement("ledger",65f,14f,259f,227f),EngravingPlacement("libraryStamp",356f,48f,151f,191f),EngravingPlacement("scroll",525f,45f,96f,188f))),
    102 to EngravingScene("d",listOf(EngravingPlacement("cardPacket",72f,22f,256f,221f),EngravingPlacement("hourglass",355f,20f,126f,219f),EngravingPlacement("quill",510f,29f,91f,184f))),
    103 to EngravingScene("d",listOf(EngravingPlacement("bookmarkRibbon",83f,15f,125f,225f),EngravingPlacement("boundBook",237f,11f,220f,230f),EngravingPlacement("fern",497f,16f,117f,224f))),
    104 to EngravingScene("a",listOf(EngravingPlacement("bookIndex",343f,9f,218f,231f),EngravingPlacement("shelf",46f,31f,262f,207f),EngravingPlacement("key",526f,128f,85f,112f))),
    105 to EngravingScene("d",listOf(EngravingPlacement("ledger",71f,24f,264f,212f),EngravingPlacement("clock",372f,33f,175f,175f),EngravingPlacement("bookmarkRibbon",544f,14f,77f,202f))),
    106 to EngravingScene("d",listOf(EngravingPlacement("cardPacket",343f,18f,234f,219f),EngravingPlacement("calendar",70f,17f,229f,225f))),
    107 to EngravingScene("d",listOf(EngravingPlacement("folio",78f,28f,266f,211f),EngravingPlacement("quill",360f,8f,121f,222f),EngravingPlacement("bookmarkRibbon",493f,25f,100f,202f))),
    108 to EngravingScene("w",listOf(EngravingPlacement("bookIndex",78f,18f,243f,224f),EngravingPlacement("globe",351f,19f,208f,218f),EngravingPlacement("compass",534f,121f,88f,88f))),
    109 to EngravingScene("d",listOf(EngravingPlacement("quotationSlip",57f,35f,259f,208f),EngravingPlacement("botanicalTwin",344f,7f,193f,235f),EngravingPlacement("quill",527f,10f,86f,191f))),
    110 to EngravingScene("d",listOf(EngravingPlacement("bookIndex",65f,13f,233f,229f),EngravingPlacement("ledger",307f,30f,217f,211f),EngravingPlacement("libraryStamp",512f,132f,102f,106f))),
    111 to EngravingScene("d",listOf(EngravingPlacement("cardPacket",74f,27f,230f,213f),EngravingPlacement("hourglass",325f,12f,140f,228f),EngravingPlacement("bookmarkRibbon",504f,12f,89f,221f))),
    112 to EngravingScene("d",listOf(EngravingPlacement("ledger",65f,15f,270f,227f),EngravingPlacement("botanicalTwin",353f,5f,163f,237f),EngravingPlacement("libraryStamp",523f,132f,95f,105f))),
    113 to EngravingScene("d",listOf(EngravingPlacement("books",53f,40f,252f,202f),EngravingPlacement("boundBook",330f,8f,196f,232f),EngravingPlacement("wax",520f,130f,94f,106f))),
    114 to EngravingScene("d",listOf(EngravingPlacement("letter",50f,30f,260f,212f),EngravingPlacement("quotationSlip",322f,18f,239f,223f),EngravingPlacement("bookmarkRibbon",537f,12f,70f,180f))),
    115 to EngravingScene("d",listOf(EngravingPlacement("openBook",53f,50f,298f,189f),EngravingPlacement("magnifier",360f,18f,190f,204f),EngravingPlacement("bookmarkRibbon",541f,6f,72f,177f))),
    116 to EngravingScene("d",listOf(EngravingPlacement("quotationSlip",60f,30f,230f,207f),EngravingPlacement("letter",324f,39f,246f,200f),EngravingPlacement("magnifier",235f,9f,151f,161f))),
    117 to EngravingScene("d",listOf(EngravingPlacement("letter",78f,25f,230f,208f),EngravingPlacement("quotationSlip",300f,18f,215f,220f),EngravingPlacement("quill",490f,16f,105f,212f))),
    118 to EngravingScene("d",listOf(EngravingPlacement("openBook",62f,42f,326f,196f),EngravingPlacement("bookmarkRibbon",410f,5f,83f,211f),EngravingPlacement("quotationSlip",480f,65f,121f,173f))),
    119 to EngravingScene("d",listOf(EngravingPlacement("letter",62f,36f,276f,205f),EngravingPlacement("quill",350f,15f,142f,225f),EngravingPlacement("bookIndex",488f,73f,119f,164f))),
    120 to EngravingScene("w",listOf(EngravingPlacement("letterBox",62f,36f,276f,205f),EngravingPlacement("paperFan",350f,15f,142f,225f),EngravingPlacement("wax",488f,73f,119f,164f))),
    121 to EngravingScene("d",listOf(EngravingPlacement("camera",62f,36f,276f,205f),EngravingPlacement("folio",350f,15f,142f,225f),EngravingPlacement("magnifier",488f,73f,119f,164f))),
    122 to EngravingScene("d",listOf(EngravingPlacement("quotationSlip",62f,36f,276f,205f),EngravingPlacement("spectacles",350f,15f,142f,225f),EngravingPlacement("bookmarkRibbon",488f,73f,119f,164f))),
    123 to EngravingScene("w",listOf(EngravingPlacement("inkwell",62f,36f,276f,205f),EngravingPlacement("quill",350f,15f,142f,225f),EngravingPlacement("paperFan",488f,73f,119f,164f))),
    124 to EngravingScene("w",listOf(EngravingPlacement("openBook",62f,36f,276f,205f),EngravingPlacement("tea",350f,15f,142f,225f),EngravingPlacement("spectacles",488f,73f,119f,164f))),
    125 to EngravingScene("a",listOf(EngravingPlacement("globe",62f,36f,276f,205f),EngravingPlacement("map",350f,15f,142f,225f),EngravingPlacement("bookIndex",488f,73f,119f,164f))),
    126 to EngravingScene("a",listOf(EngravingPlacement("cabinet",62f,36f,276f,205f),EngravingPlacement("boundBook",350f,15f,142f,225f),EngravingPlacement("key",488f,73f,119f,164f))),
    127 to EngravingScene("d",listOf(EngravingPlacement("cardPacket",62f,36f,276f,205f),EngravingPlacement("hourglass",350f,15f,142f,225f),EngravingPlacement("ledger",488f,73f,119f,164f))),
    128 to EngravingScene("a",listOf(EngravingPlacement("shelf",62f,36f,276f,205f),EngravingPlacement("bookmarkRibbon",350f,15f,142f,225f),EngravingPlacement("flowers",488f,73f,119f,164f))),
    129 to EngravingScene("g",listOf(EngravingPlacement("crest",62f,36f,276f,205f),EngravingPlacement("fern",350f,15f,142f,225f),EngravingPlacement("letter",488f,73f,119f,164f))),
    130 to EngravingScene("a",listOf(EngravingPlacement("lock",62f,36f,276f,205f),EngravingPlacement("key",350f,15f,142f,225f),EngravingPlacement("folio",488f,73f,119f,164f))),
    131 to EngravingScene("a",listOf(EngravingPlacement("chest",62f,36f,276f,205f),EngravingPlacement("libraryStamp",350f,15f,142f,225f),EngravingPlacement("ledger",488f,73f,119f,164f))),
    132 to EngravingScene("w",listOf(EngravingPlacement("spectacles",62f,36f,276f,205f),EngravingPlacement("openBook",350f,15f,142f,225f),EngravingPlacement("lantern",488f,73f,119f,164f))),
    133 to EngravingScene("g",listOf(EngravingPlacement("calendar",62f,36f,276f,205f),EngravingPlacement("bell",350f,15f,142f,225f),EngravingPlacement("botanicalTwin",488f,73f,119f,164f))),
    134 to EngravingScene("a",listOf(EngravingPlacement("bookIndex",76f,8f,209f,235f),EngravingPlacement("globe",303f,24f,214f,215f),EngravingPlacement("key",524f,119f,86f,119f))),
    135 to EngravingScene("d",listOf(EngravingPlacement("openBook",62f,49f,298f,193f),EngravingPlacement("magnifier",361f,18f,218f,222f))),
    136 to EngravingScene("d",listOf(EngravingPlacement("letter",64f,27f,238f,215f),EngravingPlacement("openBook",327f,15f,205f,227f),EngravingPlacement("spectacles",535f,68f,84f,174f))),
    137 to EngravingScene("d",listOf(EngravingPlacement("balance",64f,27f,238f,215f),EngravingPlacement("paperFan",327f,15f,205f,227f),EngravingPlacement("quill",535f,68f,84f,174f))),
    138 to EngravingScene("w",listOf(EngravingPlacement("letterBox",64f,27f,238f,215f),EngravingPlacement("letter",327f,15f,205f,227f),EngravingPlacement("key",535f,68f,84f,174f))),
    139 to EngravingScene("d",listOf(EngravingPlacement("bell",64f,27f,238f,215f),EngravingPlacement("openBook",327f,15f,205f,227f),EngravingPlacement("quill",535f,68f,84f,174f))),
    140 to EngravingScene("g",listOf(EngravingPlacement("rootChart",64f,27f,238f,215f),EngravingPlacement("fern",327f,15f,205f,227f),EngravingPlacement("bookIndex",535f,68f,84f,174f))),
    141 to EngravingScene("g",listOf(EngravingPlacement("botanicalTwin",64f,27f,238f,215f),EngravingPlacement("openBook",327f,15f,205f,227f),EngravingPlacement("magnifier",535f,68f,84f,174f))),
    142 to EngravingScene("a",listOf(EngravingPlacement("scroll",64f,27f,238f,215f),EngravingPlacement("ledger",327f,15f,205f,227f),EngravingPlacement("hourglass",535f,68f,84f,174f))),
    143 to EngravingScene("d",listOf(EngravingPlacement("quotationSlip",64f,27f,238f,215f),EngravingPlacement("spectacles",327f,15f,205f,227f),EngravingPlacement("inkwell",535f,68f,84f,174f))),
    144 to EngravingScene("a",listOf(EngravingPlacement("folio",64f,27f,238f,215f),EngravingPlacement("paperFan",327f,15f,205f,227f),EngravingPlacement("bookmarkRibbon",535f,68f,84f,174f))),
    145 to EngravingScene("a",listOf(EngravingPlacement("boundBook",64f,27f,238f,215f),EngravingPlacement("bookIndex",327f,15f,205f,227f),EngravingPlacement("flowers",535f,68f,84f,174f))),
    146 to EngravingScene("w",listOf(EngravingPlacement("openBook",64f,27f,238f,215f),EngravingPlacement("spectacles",327f,15f,205f,227f),EngravingPlacement("candle",535f,68f,84f,174f))),
    147 to EngravingScene("d",listOf(EngravingPlacement("bookmarkRibbon",64f,27f,238f,215f),EngravingPlacement("ledger",327f,15f,205f,227f),EngravingPlacement("quill",535f,68f,84f,174f))),
    148 to EngravingScene("w",listOf(EngravingPlacement("globe",64f,27f,238f,215f),EngravingPlacement("compass",327f,15f,205f,227f),EngravingPlacement("bookIndex",535f,68f,84f,174f))),
    149 to EngravingScene("a",listOf(EngravingPlacement("cabinet",64f,27f,238f,215f),EngravingPlacement("ledger",327f,15f,205f,227f),EngravingPlacement("key",535f,68f,84f,174f))),
    150 to EngravingScene("g",listOf(EngravingPlacement("scroll",64f,27f,238f,215f),EngravingPlacement("flowers",327f,15f,205f,227f),EngravingPlacement("quotationSlip",535f,68f,84f,174f))),
    151 to EngravingScene("a",listOf(EngravingPlacement("shelf",64f,27f,238f,215f),EngravingPlacement("boundBook",327f,15f,205f,227f),EngravingPlacement("wax",535f,68f,84f,174f))),
    152 to EngravingScene("d",listOf(EngravingPlacement("boundBook",64f,27f,238f,215f),EngravingPlacement("paperFan",327f,15f,205f,227f),EngravingPlacement("libraryStamp",535f,68f,84f,174f))),
    153 to EngravingScene("d",listOf(EngravingPlacement("ledger",64f,27f,238f,215f),EngravingPlacement("quill",327f,15f,205f,227f),EngravingPlacement("inkwell",535f,68f,84f,174f))),
    154 to EngravingScene("d",listOf(EngravingPlacement("cardPacket",64f,27f,238f,215f),EngravingPlacement("calendar",327f,15f,205f,227f),EngravingPlacement("hourglass",535f,68f,84f,174f))),
    155 to EngravingScene("d",listOf(EngravingPlacement("desk",60f,49f,295f,190f),EngravingPlacement("paperFan",385f,19f,207f,223f))),
    156 to EngravingScene("a",listOf(EngravingPlacement("ledger",69f,12f,244f,230f),EngravingPlacement("key",350f,35f,152f,207f),EngravingPlacement("libraryStamp",513f,110f,100f,128f))),
    157 to EngravingScene("d",listOf(EngravingPlacement("bell",78f,28f,176f,204f),EngravingPlacement("quotationSlip",248f,70f,250f,167f),EngravingPlacement("openBook",460f,111f,151f,126f)))
)
private val engravingDay = mapOf("ink" to Color(0xFF554937), "paper" to Color(0xFFE8D9B7), "light" to Color(0xFFF6EDD4), "shade" to Color(0xFFD2C5A8), "leather" to Color(0xFF7D5D4B), "wood" to Color(0xFFAA8259), "sage" to Color(0xFF87977A), "leaf" to Color(0xFF536C51), "gold" to Color(0xFFB99A65), "rose" to Color(0xFFB87567), "sky" to Color(0xFFA6B9B7), "stone" to Color(0xFFC2AC88), "muted" to Color(0xFF8D806A), "flame" to Color(0xFFE1BD77))
private val engravingNight = mapOf("ink" to Color(0xFF978D7B), "paper" to Color(0xFF726C61), "light" to Color(0xFFD5C69D), "shade" to Color(0xFF253443), "leather" to Color(0xFF513F43), "wood" to Color(0xFF665345), "sage" to Color(0xFF445D53), "leaf" to Color(0xFF6F8C76), "gold" to Color(0xFFBE9A5B), "rose" to Color(0xFF8B5E59), "sky" to Color(0xFF384E62), "stone" to Color(0xFF746E67), "muted" to Color(0xFF6F7774), "flame" to Color(0xFFE9BF76))

internal fun heritageScene(page: ChildPage): Int = when (page.kind) {
    ChildKind.TRANSLATION_STUDIO -> when (page.index) { 0 -> 1; 1 -> 6; 2 -> 7; 3 -> 8; 4 -> 10; 5 -> 11; 6 -> 12; 7 -> 9; 8 -> 68; 9 -> 69; 10 -> 116; 11 -> 157; else -> 1 }
    ChildKind.TRANSLATION -> when (page.index) { 1 -> 3; 2 -> 13; else -> 2 }
    ChildKind.CONVERSATION -> if (page.index == 3) 114 else if (page.index == 2) 88 else if (page.index == 1) 5 else 4
    ChildKind.WRITING_STUDIO -> when (page.index) { 1 -> 16; 2 -> 17; 3 -> 18; 4 -> 19; 5 -> 20; 6 -> 21; 7 -> 109; else -> 14 }
    ChildKind.DRAFT_EDITOR -> if(page.index == 1) 107 else 15
    ChildKind.READING_LIBRARY -> when (page.index) { 1 -> 23; 2 -> 24; 3 -> 25; 4 -> 26; 5 -> 27; 6 -> 28; 7 -> 29; 8 -> 115; else -> 22 }
    ChildKind.LANGUAGES -> when (page.index) { 1 -> 32; 2 -> 34; 3 -> 110; else -> 30 }
    ChildKind.LANGUAGE -> if (page.index < 0) 33 else if(page.index > 0) 108 else 31
    ChildKind.WORD_ACTIONS -> when (page.index) { 1 -> 35; 2 -> 38; 3 -> 39; 4 -> 40; 5 -> 41; else -> 74 }
    ChildKind.IDIOM -> if (page.key.isBlank()) 36 else 37
    ChildKind.IDIOM_PASSAGE -> if (page.index == 0) 77 else 78
    ChildKind.WORD_SECTION,ChildKind.WORD_PASSAGE -> {
        val first = when(page.key) {
            "Meanings" -> 89
            "Synonyms" -> 91
            "Antonyms" -> 93
            "Etymology" -> 95
            "Usage Examples" -> 97
            "Related Words" -> 99
            else -> 89
        }
        first + if(page.kind == ChildKind.WORD_PASSAGE) 1 else 0
    }
    ChildKind.SOURCES -> 101
    ChildKind.PROFILE -> 57
    ChildKind.PRACTICE -> when(page.index) { 1 -> 43; 2 -> 102; 3 -> 111; else -> 42 }
    ChildKind.STUDY_LIST -> when (page.index) { 1 -> 44; 2 -> 45; 3 -> 46; else -> 50 }
    ChildKind.COLLECTION -> when (page.index) { 2 -> 48; 1 -> 75; 3 -> 104; 4 -> 87; else -> if(page.key == "Favorites") 103 else 47 }
    ChildKind.NOTE_EDITOR -> 49
    ChildKind.NOTE -> if (page.index == 1) 86 else 70
    ChildKind.NEW_NOTE -> 71
    ChildKind.NEW_STUDY_LIST -> if(page.index == 1) 106 else 72
    ChildKind.ADD_TO_STUDY -> 83
    ChildKind.EDIT_STUDY_LIST -> 76
    ChildKind.NEW_TEMPLATE -> 73
    ChildKind.EDIT_TEMPLATE -> 79
    ChildKind.TEMPLATE -> 84
    ChildKind.TEMPLATE_DRAFT -> 85
    ChildKind.HISTORY -> if (page.index == 1) 51 else 105
    ChildKind.ONBOARDING -> when (page.index) { 1 -> 53; 2 -> 54; 3 -> 55; 4 -> 56; 5 -> 57; else -> 52 }
    ChildKind.SETTINGS -> when (page.index) { 1 -> 60; 2 -> 61; 3 -> 62; 4 -> 63; 5 -> 64; 6 -> 65; 7 -> 66; 8 -> 67; 9 -> 80; 10 -> 81; 11 -> 82; 12 -> 112; 13 -> 113; 14 -> 117; 15 -> 118; 17 -> 134; 19 -> 155; 20 -> 156; 18 -> when(page.key){"2"->136; "3"->137; "13"->138; "35"->139; "38"->140; "39"->141; "40"->142; "41"->143; "9"->144; "24"->145; "25"->146; "28"->147; "31"->148; "33"->149; "37"->150; "47"->151; "48"->152; "49"->153; "50"->154;else->135}; 16 -> when(page.key){"translation" -> 119; "communication" -> 120; "documents" -> 121; "text-selection" -> 122; "writing" -> 123; "reading" -> 124; "languages" -> 125; "offline-storage" -> 126; "study" -> 127; "personal-library" -> 128; "profile" -> 129; "privacy" -> 130; "backup" -> 131; "accessibility" -> 132; "reminders" -> 133; else -> 67}; else -> 59 }
}

private fun engravingLayers(id:Int):List<EngravingLayer> {
    val scene = engravingScenes[id] ?: return emptyList()
    val output = mutableListOf<EngravingLayer>()
    fun append(shape:EngravingShape,placement:EngravingPlacement?) {
        val path = PathParser.createPathFromPathData(shape.path) ?: return
        if (placement != null) {
            val matrix = android.graphics.Matrix()
            matrix.setScale(placement.w/100f,placement.h/100f)
            matrix.postTranslate(placement.x,placement.y)
            path.transform(matrix)
        }
        output += EngravingLayer(path.asComposePath(),shape.fill,shape.stroke,
            shape.width*(placement?.let { minOf(it.w,it.h)/100f } ?: 1f),placement == null)
    }
    engravingAtmosphere[scene.setting].orEmpty().forEach { append(it,null) }
    engravingBackdrops[scene.setting].orEmpty().forEach { append(it,null) }
    scene.items.forEach { p -> engravingObjects[p.objectName].orEmpty().forEach { append(it,p) } }
    return output
}

@Composable
internal fun HeritageFrontispiece(scene:Int,isDark:Boolean,modifier:Modifier = Modifier) {
    if (com.lexicon.ui.theme.LocalQuietArtwork.current) {
        HeritageEngraving(scene, isDark, modifier)
        return
    }
    val vista = when (engravingScenes[scene]?.setting) {
        "g" -> "detail-meadow"
        "l" -> "daily-bridge"
        "w" -> "search-quote"
        "a" -> "study-quote"
        else -> "notes-quote"
    }
    val resource = resolveCountrysideDrawable("ill_hero_cottage", isDark, vista)
    val background = rememberCountrysidePainter(resource)
    Box(modifier) {
        CountrysidePainting(background, Modifier.align(Alignment.BottomEnd)
            .fillMaxWidth(.79f).fillMaxHeight().paperWash(.12f, .59f),
            fadeLeft = 0f, fadeBottom = .10f)
        if (isDark) NocturneAtmosphere(Modifier.matchParentSize())
        HeritageEngraving(scene, isDark, Modifier.align(Alignment.BottomStart)
            .fillMaxWidth(.61f).fillMaxHeight(.78f))
    }
}

@Composable
private fun HeritageEngraving(scene: Int, isDark: Boolean, modifier: Modifier) {
    val layers = remember(scene) { engravingLayers(scene) }
    val palette = if (isDark) engravingNight else engravingDay
    Canvas(modifier) {
        val factor = minOf(size.width/640f,size.height/280f)
        val offset = Offset((size.width-640f*factor)/2f,(size.height-280f*factor)/2f)
        withTransform({ translate(offset.x,offset.y); scale(factor,factor,pivot=Offset.Zero) }) {
            val wash = palette.getValue("sky")
            drawOval(brush=Brush.radialGradient(listOf(wash.copy(alpha=if (isDark) .22f else .21f),Color.Transparent),
                center=Offset(320f,147f),radius=275f),topLeft=Offset(28f,15f),size=Size(584f,252f))
            val setting = engravingScenes[scene]?.setting
            if (isDark && (setting == "g" || setting == "l")) {
                val light = palette.getValue("flame")
                listOf(Offset(103f,30f),Offset(179f,19f),Offset(438f,24f),Offset(537f,35f),Offset(576f,64f)).forEachIndexed { index, point ->
                    drawCircle(light.copy(alpha=.32f),radius=if (index % 2 == 0) 1.7f else 1.1f,center=point)
                }
            }
            layers.forEach { layer ->
                palette[layer.fill]?.let { fill -> drawPath(layer.path,fill.copy(alpha=if (layer.background) .32f else .94f)) }
                palette[layer.stroke]?.let { ink ->
                    if (layer.width > 0) drawPath(layer.path,ink.copy(alpha=if (layer.background) .40f else .80f),
                        style=Stroke(width=layer.width,cap=StrokeCap.Round,join=StrokeJoin.Round))
                }
            }
        }
    }
}
