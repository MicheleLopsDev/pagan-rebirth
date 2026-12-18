package io.github.michelelopsdev.paganrebirth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Sul telefono, quando il gioco non è ancora estratto (docs/61): si sceglie la cartella dove c'è Pagan e l'app estrae
 * da sola. [status] è l'avanzamento (allora il bottone non c'è) o il motivo per cui la cartella non andava.
 */
@Composable
fun GameMissing(status: String?, pick: () -> Unit) {
    val working = status?.startsWith(WORKING) == true
    Box(Modifier.fillMaxSize().background(Color.Black).padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            BasicText(
                "Pagan Rebirth ha bisogno dei file del gioco originale.\nCopia sul telefono la cartella di Ultima VIII installato " +
                    "(quella con STATIC, USECODE e SOUND) e sceglila qui: l'app la estrae una volta sola.",
                style = TextStyle(color = Color.White, fontSize = 16.sp, textAlign = TextAlign.Center),
            )
            if (!working) {
                Box(
                    Modifier.background(Color(0xFF333333), RoundedCornerShape(10.dp)).border(2.dp, Color.White, RoundedCornerShape(10.dp))
                        .pointerInput(Unit) { detectTapGestures { pick() } }.padding(horizontal = 24.dp, vertical = 14.dp),
                ) {
                    BasicText("Scegli la cartella di Pagan", style = TextStyle(color = Color.White, fontSize = 18.sp))
                }
            }
            status?.let { BasicText(it, style = TextStyle(color = Color(0xFFFFE080), fontSize = 15.sp, textAlign = TextAlign.Center)) }
        }
    }
}

/** Il testo dell'avanzamento comincia così (finché c'è, il bottone non si vede). */
const val WORKING = "Estrazione"
