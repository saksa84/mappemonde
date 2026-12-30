package io.github.saksa84.mappemonde.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.saksa84.mappemonde.R

@Composable
fun MappemondeApp(vm: AppViewModel = viewModel()) {
    val activity = LocalActivity.current
    BackHandler { if (!vm.back()) activity?.finish() }
    QuizBackground {
        when (val load = vm.load) {
            LoadState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            is LoadState.Failed -> Text(stringResource(R.string.loading_error, load.message), Modifier.align(Alignment.Center), color = QuizColors.Wrong)
            is LoadState.Ready -> when (vm.screen) {
                Screen.HOME -> HomeScreen(vm, load.levels)
                Screen.LEVELS -> LevelsScreen(vm, load.levels)
                Screen.GAME -> vm.game?.let { GameScreen(vm, load.world, it) }
                Screen.RESULT -> ResultScreen(vm, load.world)
                Screen.SETTINGS -> SettingsScreen(vm)
                Screen.STATS -> StatsScreen(vm, load.levels)
                Screen.STATS_LEVEL -> vm.statsLevel?.let { StatsLevelScreen(vm, load.world, it) }
            }
        }
    }
    if (vm.confirmingQuit) AlertDialog(
        onDismissRequest = { vm.quit(false) },
        title = { Text(stringResource(R.string.quit_title)) },
        text = {
            val played = vm.answered()
            Text(if (played == 0) stringResource(R.string.quit_message) else pluralStringResource(R.plurals.quit_message_played, played, played))
        },
        confirmButton = { TextButton({ vm.quit(true) }) { Text(stringResource(R.string.quit_confirm)) } },
        dismissButton = { TextButton({ vm.quit(false) }) { Text(stringResource(R.string.quit_stay)) } },
    )
}
