package com.sazumi.chatto

import android.content.Intent
import android.graphics.Color as SystemColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

private val sazumi_tabs = setOf("chats", "stories", "calls")

class Nav(private val sazumi_stack: SnapshotStateList<String>) {
    var sazumi_story_photo: ByteArray? = null
    val sazumi_top get() = sazumi_stack.last()
    val sazumi_deep get() = sazumi_stack.size > 1
    var sazumi_way = 1
        private set

    fun go(sazumi_screen: String) {
        val sazumi_index = sazumi_stack.indexOf(sazumi_screen)
        sazumi_way = if (sazumi_index < 0) 1 else -1
        if (sazumi_index < 0) sazumi_stack.add(sazumi_screen)
        else while (sazumi_stack.size > sazumi_index + 1) sazumi_stack.removeAt(sazumi_stack.lastIndex)
    }

    fun swap(sazumi_screen: String) {
        home()
        go(sazumi_screen)
    }

    fun back() {
        sazumi_way = -1
        if (sazumi_stack.size > 1) sazumi_stack.removeAt(sazumi_stack.lastIndex)
    }

    fun home() {
        sazumi_way = -1
        while (sazumi_stack.size > 1) sazumi_stack.removeAt(sazumi_stack.lastIndex)
    }
}

class MainActivity : ComponentActivity() {
    private var sazumi_wanted by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            SystemBarStyle.light(SystemColor.TRANSPARENT, SystemColor.TRANSPARENT),
            SystemBarStyle.light(SystemColor.TRANSPARENT, SystemColor.TRANSPARENT),
        )
        val sazumi_engine = (application as App).sazumi_engine
        if (savedInstanceState == null) read(intent)
        lifecycleScope.launch {
            sazumi_engine.sazumi_calls.sazumi_now.collect {
                if (Build.VERSION.SDK_INT >= 27) {
                    val sazumi_live = it != null && it.sazumi_phase != CallPhase.Ended
                    setShowWhenLocked(sazumi_live)
                    setTurnScreenOn(sazumi_live)
                }
            }
        }
        setContent {
            CompositionLocalProvider(LocalEngine provides sazumi_engine) {
                Box(Modifier.fillMaxSize().background(sazumi_paper)) {
                    val sazumi_stage by sazumi_engine.sazumi_stage.collectAsStateWithLifecycle()
                    when (sazumi_stage) {
                        Stage.Loading -> Unit
                        Stage.SignIn -> SignInFlow()
                        Stage.Restore -> RestoreScreen()
                        Stage.Profile -> EditScreen(null) {}
                        Stage.Elsewhere -> ElsewhereScreen()
                        Stage.Home -> CallFrame { Home(sazumi_wanted) { sazumi_wanted = "" } }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    private fun read(sazumi_intent: Intent) {
        sazumi_wanted = sazumi_intent.getStringExtra(Notifier.sazumi_chat_key).orEmpty()
        val sazumi_answer = sazumi_intent.getStringExtra(Notifier.sazumi_answer_key).orEmpty()
        if (sazumi_answer.isNotEmpty()) (application as App).sazumi_engine.sazumi_calls.sazumi_answering.value = sazumi_answer
    }
}

@Composable
private fun Home(sazumi_wanted: String, sazumi_handled: () -> Unit) {
    val sazumi_stack = rememberSaveable(
        saver = listSaver<SnapshotStateList<String>, String>({ it.toList() }, { it.toMutableStateList() }),
    ) {
        listOf("chats").toMutableStateList()
    }
    val sazumi_nav = remember(sazumi_stack) { Nav(sazumi_stack) }
    val sazumi_holder = rememberSaveableStateHolder()
    val sazumi_editing_story = "addstory" in sazumi_stack
    LaunchedEffect(sazumi_editing_story) {
        if (!sazumi_editing_story) {
            sazumi_holder.removeState("addstory")
            sazumi_nav.sazumi_story_photo = null
        }
    }
    LaunchedEffect(sazumi_wanted) {
        if (sazumi_wanted.isNotEmpty()) {
            sazumi_nav.swap("room:$sazumi_wanted")
            sazumi_handled()
        }
    }
    BackHandler(sazumi_nav.sazumi_deep) { sazumi_nav.back() }
    AnimatedContent(
        sazumi_nav.sazumi_top,
        Modifier.fillMaxSize(),
        transitionSpec = {
            val sazumi_way = if (initialState in sazumi_tabs && targetState in sazumi_tabs) 0 else sazumi_nav.sazumi_way
            (fadeIn(calm()) + slideInHorizontally(calm()) { it / 8 * sazumi_way })
                .togetherWith(fadeOut(quick()) + slideOutHorizontally(calm()) { -it / 16 * sazumi_way })
        },
        label = "screen",
    ) { sazumi_screen ->
        sazumi_holder.SaveableStateProvider(sazumi_screen) {
            CompositionLocalProvider(LocalVeil provides remember { Animatable(0f) }) {
                Box(Modifier.fillMaxSize().background(sazumi_paper)) { Screen(sazumi_screen, sazumi_nav) }
            }
        }
    }
}

@Composable
private fun Screen(sazumi_screen: String, sazumi_nav: Nav) {
    val sazumi_id = sazumi_screen.substringAfter(':', "")
    when (sazumi_screen.substringBefore(':')) {
        "chats" -> ChatsScreen(sazumi_nav)
        "calls" -> CallsScreen(sazumi_nav)
        "stories" -> StoriesScreen(sazumi_nav)
        "room" -> RoomScreen(sazumi_id, sazumi_nav)
        "profile" -> ProfileScreen(sazumi_nav)
        "edit" -> EditScreen(sazumi_nav) { sazumi_nav.back() }
        "new" -> NewChatScreen(sazumi_nav)
        "group" -> GroupScreen(sazumi_id, sazumi_nav)
        "groupedit" -> GroupEditScreen(sazumi_id, sazumi_nav)
        "person" -> PersonScreen(sazumi_id, sazumi_nav)
        "code" -> CodeScreen(sazumi_id, sazumi_nav)
        "scan" -> ScanScreen(sazumi_id, sazumi_nav)
        "story" -> StoryScreen(sazumi_id, sazumi_nav)
        "mystory" -> MyStoryScreen(sazumi_nav)
        "addstory" -> AddStoryScreen(sazumi_nav)
        "close" -> CloseFriendsScreen(sazumi_nav)
        "backup" -> BackupScreen(sazumi_nav)
        "blocked" -> BlockedScreen(sazumi_nav)
        "about" -> AboutScreen(sazumi_nav)
    }
}

@Composable
private fun ElsewhereScreen() {
    val sazumi_engine = LocalEngine.current
    val sazumi_scope = rememberCoroutineScope()
    var sazumi_busy by remember { mutableStateOf(false) }
    var sazumi_problem by remember { mutableStateOf("") }
    Page("Chatto", null, sazumi_tall = true, sazumi_head = {
        Head {
            Box(Modifier.size(104.dp).background(Color.White, CircleShape), Alignment.Center) {
                Glyph(Icons.sazumi_phone, 44.dp, sazumi_color = sazumi_berry)
            }
            Txt("Chatto is now on another phone", Modifier.padding(top = 16.dp), 22, 800, sazumi_spacing = -.02f, sazumi_align = TextAlign.Center)
            Txt(
                "Your account works on one phone at a time. Nothing is sent from this phone until you move it back here.",
                Modifier.padding(top = 6.dp).widthIn(max = 420.dp), sazumi_align = TextAlign.Center,
            )
        }
    }) {
        if (sazumi_problem.isNotEmpty()) Txt(sazumi_problem, Modifier.padding(bottom = 12.dp), 14, 600, sazumi_wine)
        MainButton("Use Chatto here", sazumi_ready = !sazumi_busy) {
            sazumi_busy = true
            sazumi_scope.launch {
                runCatching { sazumi_engine.enter() }.onFailure { sazumi_problem = explain(it) }
                sazumi_busy = false
            }
        }
        Spacer(Modifier.height(8.dp))
        SoftButton("Log out") {
            if (!sazumi_busy) {
                sazumi_busy = true
                sazumi_scope.launch { sazumi_engine.logOut() }
            }
        }
    }
}
