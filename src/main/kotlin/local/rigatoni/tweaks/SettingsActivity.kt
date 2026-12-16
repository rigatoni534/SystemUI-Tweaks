package local.rigatoni.tweaks

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.concurrent.thread
import kotlin.math.roundToInt

class SettingsActivity : ComponentActivity() {
    companion object {
        var visible = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Updater.schedule(this)
        val prefs = getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE)
        setContent {
            val context = LocalContext.current
            val scheme = if (isSystemInDarkTheme()) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            MaterialTheme(colorScheme = scheme) { App(prefs) }
        }
    }

    override fun onStart() {
        super.onStart()
        visible = true
    }

    override fun onStop() {
        super.onStop()
        visible = false
    }
}

private fun send(context: Context, prefs: SharedPreferences, ping: Boolean, stock: Boolean, result: (Boolean) -> Unit) {
    val intent = Intent(Config.ACTION).setPackage("com.android.systemui")
    intent.putExtra("ping", ping)
    intent.putExtra("stock", stock)
    Config.putExtras(intent, prefs)
    context.sendOrderedBroadcast(intent, null, object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = result(resultCode == 1)
    }, null, 0, null, null)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun App(prefs: SharedPreferences) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var revision by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) { send(context, prefs, ping = true, stock = false) { running = it } }

    val page = pages[tab]
    val behavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(behavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            LargeTopAppBar(
                title = { Text(page.title, fontWeight = FontWeight.SemiBold) },
                scrollBehavior = behavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                pages.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = index == tab,
                        onClick = { tab = index },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(item.label, maxLines = 1, softWrap = false) },
                    )
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    send(context, prefs, ping = false, stock = false) { ok ->
                        running = ok
                        Toast.makeText(context, if (ok) "Applied, restarting System UI" else "Module isn't running", Toast.LENGTH_SHORT).show()
                    }
                },
                shape = RoundedCornerShape(20.dp),
                icon = { Icon(Icons.Rounded.Check, contentDescription = null) },
                text = { Text("Apply") },
            )
        },
    ) { padding ->
        AnimatedContent(
            targetState = tab,
            transitionSpec = { fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith fadeOut() },
            modifier = Modifier.padding(padding),
            label = "page",
        ) { current ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                if (running == false) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    ) {
                        Text(
                            "The module isn't running. Enable it for System UI and Settings in LSPosed / Vector, then restart System UI.",
                            Modifier.padding(20.dp),
                        )
                    }
                }
                key(revision) {
                    pages[current].groups.forEach { group ->
                        GroupTitle(group.title)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            group.options.forEachIndexed { index, option ->
                                Segment(index, group.options.size) { OptionRow(option, prefs) }
                            }
                        }
                    }
                    if (current == pages.lastIndex) MoreExtras(prefs) { revision++ }
                }
                Spacer(Modifier.height(96.dp))
            }
        }
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 12.dp, top = 20.dp, bottom = 8.dp),
    )
}

/** One row of a grouped list: big corners at the ends of the group, small ones between rows. */
@Composable
private fun Segment(index: Int, count: Int, content: @Composable () -> Unit) {
    val top = if (index == 0) 28.dp else 6.dp
    val bottom = if (index == count - 1) 28.dp else 6.dp
    Surface(
        color = MaterialTheme.colorScheme.surfaceBright,
        shape = RoundedCornerShape(top, top, bottom, bottom),
        modifier = Modifier.fillMaxWidth(),
        content = content,
    )
}

@Composable
private fun OptionRow(option: Option, prefs: SharedPreferences) {
    when (option) {
        is Toggle -> {
            var checked by remember { mutableStateOf(Config.on(prefs, option.key)) }
            SwitchRow(option.title, option.summary, checked) {
                checked = it
                prefs.edit().putBoolean(option.key, it).apply()
            }
        }
        is Slide -> {
            val range = Config.NUMBER_RANGES[Config.NUMBER_KEYS.indexOf(option.key)]
            var value by remember { mutableFloatStateOf(Config.number(prefs, option.key).toFloat()) }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(option.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape) {
                        Text(
                            "${value.roundToInt()}${option.unit}",
                            Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                Slider(
                    value = value,
                    onValueChange = { value = it },
                    onValueChangeFinished = { prefs.edit().putInt(option.key, value.roundToInt()).apply() },
                    valueRange = range[0].toFloat()..range[1].toFloat(),
                )
            }
        }
        is Pick -> {
            var selected by remember { mutableIntStateOf(Config.choice(prefs, option.key)) }
            Column(Modifier.padding(vertical = 14.dp)) {
                Row(Modifier.padding(horizontal = 20.dp)) {
                    Text(option.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(option.names[selected], style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    option.swatches.forEachIndexed { index, colors ->
                        val active = index == selected
                        val corner by animateDpAsState(if (active) 14.dp else 22.dp, spring(Spring.DampingRatioMediumBouncy), label = "corner")
                        val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
                        val list = colors.map { Color(it) }
                        Box(
                            Modifier.size(44.dp).clip(shape)
                                .background(if (list.size == 1) Brush.linearGradient(list + list) else Brush.sweepGradient(list))
                                .border(if (active) 3.dp else 1.dp, if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant, shape)
                                .clickable {
                                    selected = index
                                    prefs.edit().putInt(option.key, index).apply()
                                },
                        )
                    }
                }
            }
        }
        is Field -> {
            var text by remember { mutableStateOf(prefs.getString(option.key, "") ?: "") }
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    prefs.edit().putString(option.key, it).apply()
                },
                label = { Text(option.title) },
                placeholder = { Text(option.hint) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun SwitchRow(title: String, summary: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.clickable { onChange(!checked) }.heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (summary != null) {
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            thumbContent = {
                Icon(if (checked) Icons.Rounded.Check else Icons.Rounded.Close, contentDescription = null, Modifier.size(16.dp))
            },
        )
    }
}

@Composable
private fun ActionRow(title: String, onClick: () -> Unit) {
    Row(Modifier.clickable(onClick = onClick).fillMaxWidth().padding(20.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun MoreExtras(prefs: SharedPreferences, onReset: () -> Unit) {
    val context = LocalContext.current
    var status by remember { mutableStateOf("Version ${BuildConfig.VERSION_NAME}") }
    var busy by remember { mutableStateOf(false) }
    var auto by remember { mutableStateOf(Updater.autoEnabled(context)) }

    GroupTitle("Updates")
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Segment(0, 2) {
            SwitchRow("Auto-update", "Checks GitHub every few hours and installs new releases", auto) {
                auto = it
                Updater.prefs(context).edit().putBoolean("auto", it).apply()
                Updater.schedule(context)
            }
        }
        Segment(1, 2) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(status, Modifier.weight(1f).padding(end = 12.dp), style = MaterialTheme.typography.bodyMedium)
                FilledTonalButton(enabled = !busy, onClick = {
                    busy = true
                    status = "Checking..."
                    val app = context.applicationContext
                    thread {
                        status = try {
                            val release = Updater.check()
                            if (release == null) {
                                "You're up to date (${BuildConfig.VERSION_NAME})"
                            } else {
                                status = "Downloading ${release.version}..."
                                Updater.install(app, release)
                                "Installing ${release.version}..."
                            }
                        } catch (e: Exception) {
                            "Couldn't update: ${e.message ?: e.javaClass.simpleName}"
                        }
                        busy = false
                    }
                }) { Text("Check now") }
            }
        }
    }

    GroupTitle("Reset")
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Segment(0, 2) {
            ActionRow("Reset to Rigatoni defaults") {
                prefs.edit().clear().apply()
                onReset()
                Toast.makeText(context, "Defaults restored. Tap Apply to use them", Toast.LENGTH_SHORT).show()
            }
        }
        Segment(1, 2) {
            ActionRow("Back to the stock status bar") {
                send(context, prefs, ping = false, stock = true) { }
                prefs.edit().putBoolean("pill", false).putBoolean("icons", false).apply()
                onReset()
            }
        }
    }
}
