package dev.ujhhgtg.via.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavKey

/** Wraps miuix-nav's [NavBackStack] with duplicate-push suppression. */
class Navigator(val backStack: NavBackStack) {
    fun push(key: NavKey) {
        if (backStack.lastOrNull() == key) return
        backStack.add(key)
    }

    fun replaceAll(keys: List<NavKey>) {
        if (keys.isEmpty()) return
        backStack.clear()
        backStack.addAll(keys)
    }

    fun pop() {
        if (backStackSize() <= 1) return
        backStack.removeLastOrNull()
    }

    fun popToRoot() {
        while (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun popUntil(predicate: (NavKey) -> Boolean) {
        while (backStack.size > 1 && !predicate(backStack.last())) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun current(): NavKey? = backStack.lastOrNull()

    fun backStackSize(): Int = backStack.size
}

/** Strongly-typed result keys binding a result channel to its payload type [T]. */
sealed interface NavResultKey<T : Any> {
    data class BookmarkFolderCreated(val token: String) : NavResultKey<String>
    data class TextEdited(val target: TextEditorTarget) : NavResultKey<String>
}

/**
 * Type-safe result channel store for generic pushed routes (Navigation 3 ResultEventBus pattern).
 */
class NavResultStore {
    private val channels = mutableMapOf<NavResultKey<*>, Channel<Any>>()

    fun <T : Any> send(key: NavResultKey<T>, result: T) {
        channels.getOrPut(key) { Channel(Channel.BUFFERED) }.trySend(result)
    }

    @Composable
    @OptIn(ExperimentalCoroutinesApi::class)
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> Collect(key: NavResultKey<T>, onResult: (T) -> Unit) {
        val currentOnResult by rememberUpdatedState(onResult)
        LaunchedEffect(key) {
            val channel = channels.getOrPut(key) { Channel(Channel.BUFFERED) }
            try {
                for (value in channel) {
                    currentOnResult(value as T)
                }
            } finally {
                if (channel.isEmpty) channels.remove(key)
            }
        }
    }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> {
    error("LocalNavigator not provided")
}

val LocalNavResultStore = staticCompositionLocalOf<NavResultStore> {
    error("LocalNavResultStore not provided")
}
