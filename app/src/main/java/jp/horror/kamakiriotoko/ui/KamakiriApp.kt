package jp.horror.kamakiriotoko.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.horror.kamakiriotoko.GameViewModel
import jp.horror.kamakiriotoko.engine.AppScreen
import jp.horror.kamakiriotoko.engine.Characters
import jp.horror.kamakiriotoko.engine.EndingScript
import jp.horror.kamakiriotoko.engine.GameMode
import jp.horror.kamakiriotoko.engine.GameSession
import jp.horror.kamakiriotoko.engine.OpeningStory
import jp.horror.kamakiriotoko.ui.theme.Blood
import jp.horror.kamakiriotoko.ui.theme.Ember
import jp.horror.kamakiriotoko.ui.theme.Mist
import jp.horror.kamakiriotoko.ui.theme.Night
import jp.horror.kamakiriotoko.ui.theme.Panel

@Composable
fun KamakiriApp(vm: GameViewModel) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Night),
    ) {
        when (vm.screen) {
            AppScreen.TITLE -> TitleScreen(vm)
            AppScreen.STORY -> StoryScreen(vm)
            AppScreen.PLAYING, AppScreen.PAUSED -> PlayScreen(vm)
            AppScreen.CLEAR -> ClearScreen(vm)
            AppScreen.GAME_OVER -> GameOverScreen(vm)
        }
    }
}

@Composable
private fun TitleScreen(vm: GameViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(18.dp))
        Text("心霊スポット", color = Blood, fontSize = 14.sp, letterSpacing = 4.sp)
        Text("恐怖のカマキリ男", color = Ember, fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text("ミズキが来るまで、逃げ切れ。", color = Mist, fontSize = 15.sp)
        Spacer(Modifier.height(18.dp))
        Text("だれで逃げる？", color = Mist, fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        Characters.ALL.forEach { traits ->
            val selected = vm.character == traits.id
            val rec = vm.recordFor(traits.id, vm.mode)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .background(if (selected) Color(0xFF3A2A22) else Panel, RoundedCornerShape(12.dp))
                    .clickable { vm.selectCharacter(traits.id) }
                    .padding(12.dp),
            ) {
                Text("${traits.displayName}  ·  ${traits.traitLabel}", color = Ember, fontSize = 18.sp)
                Text(traits.traitDescription, color = Mist, fontSize = 13.sp)
                Text(
                    "最長生存 ${GameSession.formatTimePrecise(rec.bestSurviveSeconds)}   クリア ${rec.clearCount}回",
                    color = Color(0xFFB9A890),
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("モード", color = Mist)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeChip(vm, GameMode.MAIN, Modifier.weight(1f))
            ModeChip(vm, GameMode.TRIAL, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { vm.guarded(SystemClock.uptimeMillis()) { vm.startGame() } },
            colors = ButtonDefaults.buttonColors(containerColor = Blood),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("館へ入る", fontSize = 18.sp) }
        Spacer(Modifier.height(8.dp))
        Text(
            if (vm.soundOn) "サウンド ON" else "サウンド OFF",
            color = Ember,
            modifier = Modifier
                .clickable { vm.guarded(SystemClock.uptimeMillis()) { vm.toggleSound() } }
                .padding(8.dp),
        )
        Text("完全オフライン  ·  通信権限なし", color = Color(0xFF8A7B6A), fontSize = 12.sp)
    }
}

@Composable
private fun ModeChip(vm: GameViewModel, mode: GameMode, modifier: Modifier) {
    val selected = vm.mode == mode
    Column(
        modifier
            .background(if (selected) Color(0xFF3A2A22) else Panel, RoundedCornerShape(12.dp))
            .clickable { vm.selectMode(mode) }
            .padding(12.dp),
    ) {
        Text(mode.label, color = Ember, fontWeight = FontWeight.Bold)
        Text(mode.description, color = Mist, fontSize = 12.sp)
    }
}

@Composable
private fun StoryScreen(vm: GameViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("恐怖の館", color = Blood, fontSize = 14.sp)
        Text(
            OpeningStory.panels[vm.storyIndex.coerceIn(0, OpeningStory.panels.lastIndex)],
            color = Mist,
            fontSize = 22.sp,
            lineHeight = 34.sp,
        )
        Column {
            Button(
                onClick = { vm.guarded(SystemClock.uptimeMillis()) { vm.advanceStory() } },
                colors = ButtonDefaults.buttonColors(containerColor = Blood),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (vm.storyIndex >= OpeningStory.panels.lastIndex) "逃げる" else "つぎへ") }
            Spacer(Modifier.height(8.dp))
            Text(
                "スキップ",
                color = Ember,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clickable { vm.guarded(SystemClock.uptimeMillis()) { vm.skipStory() } }
                    .padding(8.dp),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PlayScreen(vm: GameViewModel) {
    LaunchedEffect(vm.screen) {
        var last = 0L
        while (vm.screen == AppScreen.PLAYING) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f)
                last = now
                vm.tick(dt, SystemClock.uptimeMillis())
            }
        }
    }

    val snap = vm.snapshot
    Box(Modifier.fillMaxSize()) {
        if (snap != null) {
            Canvas(Modifier.fillMaxSize()) {
                val cam = cameraFor(snap, size.width, size.height)
                drawMansion(snap, cam, vm.frame / 60f)
            }
            Hud(vm, snap)
        }
        if (vm.screen == AppScreen.PAUSED) {
            PauseOverlay(vm)
        }
    }
}

@Composable
private fun Hud(vm: GameViewModel, snap: jp.horror.kamakiriotoko.engine.GameSnapshot) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color(0x9907060A))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(snap.roomName, color = Ember, fontSize = 13.sp)
                Text(snap.character.displayName, color = Mist, fontSize = 12.sp)
            }
            Text(
                GameSession.formatTime(snap.remainingSeconds),
                color = if (snap.remainingSeconds <= 60f) Blood else Ember,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
            )
            Row {
                Text(
                    if (vm.soundOn) "音ON" else "音OFF",
                    color = Mist,
                    modifier = Modifier
                        .clickable { vm.guarded(SystemClock.uptimeMillis()) { vm.toggleSound() } }
                        .padding(8.dp),
                )
                Text(
                    "ポーズ",
                    color = Mist,
                    modifier = Modifier
                        .clickable { vm.guarded(SystemClock.uptimeMillis()) { vm.pause() } }
                        .padding(8.dp),
                )
            }
        }
        LinearProgressIndicator(
            progress = { snap.player.stamina.ratio },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .height(6.dp),
            color = Ember,
            trackColor = Color(0xFF2A2228),
        )
        snap.hudMessage?.let { msg ->
            Text(
                "${msg.speaker}「${msg.text}」",
                color = Mist,
                fontSize = 14.sp,
                modifier = Modifier
                    .padding(12.dp)
                    .background(Panel, RoundedCornerShape(10.dp))
                    .padding(10.dp),
            )
        }
        if (snap.player.hidden) {
            Text(
                "息をひそめている……",
                color = Ember,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            VirtualJoystick { x, y ->
                vm.moveX = x
                vm.moveY = y
            }
            Column(horizontalAlignment = Alignment.End) {
                val hideLabel = when {
                    snap.player.hidden -> "でる"
                    snap.nearbyHide != null -> "かくれる"
                    else -> "かくれる"
                }
                ActionButton(
                    label = hideLabel,
                    enabled = snap.player.hidden || snap.nearbyHide != null,
                ) { vm.queueHide() }
                Spacer(Modifier.height(10.dp))
                HoldButton("ダッシュ", active = vm.sprintHeld) { held -> vm.sprintHeld = held }
            }
        }
    }
}

@Composable
private fun PauseOverlay(vm: GameViewModel) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xCC07060A)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("ポーズ", color = Ember, fontSize = 28.sp)
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { vm.guarded(SystemClock.uptimeMillis()) { vm.resume() } },
                colors = ButtonDefaults.buttonColors(containerColor = Blood),
            ) { Text("再開") }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { vm.guarded(SystemClock.uptimeMillis()) { vm.backToTitle() } },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3A2A30)),
            ) { Text("タイトルへ") }
        }
    }
}

@Composable
private fun ClearScreen(vm: GameViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("CLEAR", color = Ember, fontSize = 16.sp, letterSpacing = 4.sp)
        Text(
            EndingScript.clearPanels[vm.endingIndex.coerceIn(0, EndingScript.clearPanels.lastIndex)],
            color = Mist,
            fontSize = 22.sp,
            lineHeight = 34.sp,
        )
        Button(
            onClick = { vm.guarded(SystemClock.uptimeMillis()) { vm.advanceEnding() } },
            colors = ButtonDefaults.buttonColors(containerColor = Blood),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (vm.endingIndex >= EndingScript.clearPanels.lastIndex) "タイトルへ" else "つぎへ")
        }
    }
}

@Composable
private fun GameOverScreen(vm: GameViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("捕まった", color = Blood, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("カマキリ男の鎌が、逃げ道を塞いだ。", color = Mist, fontSize = 16.sp)
        Spacer(Modifier.height(16.dp))
        Text("生存時間  ${GameSession.formatTimePrecise(vm.surviveRecord)}", color = Ember, fontSize = 20.sp)
        Text("最長記録  ${GameSession.formatTimePrecise(vm.bestRecord)}", color = Mist, fontSize = 16.sp)
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { vm.guarded(SystemClock.uptimeMillis()) { vm.retry() } },
            colors = ButtonDefaults.buttonColors(containerColor = Blood),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("もう一度逃げる") }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { vm.guarded(SystemClock.uptimeMillis()) { vm.backToTitle() } },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3A2A30)),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("タイトルへ") }
    }
}
