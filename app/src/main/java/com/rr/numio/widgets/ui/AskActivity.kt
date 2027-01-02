package com.rr.numio.widgets.ui

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import android.os.SystemClock
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.rr.numio.widgets.Apps
import com.rr.numio.widgets.Kind
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.LookStore
import com.rr.numio.widgets.R
import com.rr.numio.widgets.WidgetUpdater
import com.rr.numio.widgets.draw.inkOn

/**
 * The box that opens over the home screen when the Ask bar is tapped, because Android doesn't
 * allow typing inside a widget. What is typed is never saved. It is only kept in memory while
 * the box is open, or for a few minutes while the apps of the widget are being picked.
 */
class AskActivity : AppActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        val look = LookStore.get(this, id)?.takeIf { it.kind == Kind.ASK } ?: Look.default(Kind.ASK)
        enableEdgeToEdge()
        val draft = Draft.take(id)
        setContent {
            WidgetsTheme {
                AskBox(look, Apps.installed(this, look.apps), draft,
                    onClose = { finish() },
                    onEdit = { text ->
                        Draft.keep(id, text)
                        startActivity(Intent(this, EditActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                        finish()
                    },
                    onSend = { app, text ->
                        runCatching { if (app == null) Apps.sendAnywhere(this, text) else Apps.send(this, app, text) }
                        finish()
                    })
            }
        }
    }

    /** Text that was typed before going to the widget's settings. Only in memory, and gone once it is used. */
    internal object Draft {
        private const val KEPT = 5 * 60_000L
        private var id = 0
        private var text = ""
        private var since = 0L

        fun keep(id: Int, text: String) {
            this.id = id
            this.text = text
            since = SystemClock.elapsedRealtime()
        }

        fun take(id: Int): String {
            val mine = if (id == this.id && SystemClock.elapsedRealtime() - since < KEPT) text else ""
            text = ""
            return mine
        }
    }
}

@Composable
private fun AskBox(
    look: Look, apps: List<String>, draft: String, onClose: () -> Unit, onEdit: (String) -> Unit, onSend: (String?, String) -> Unit
) {
    val context = LocalContext.current
    var field by remember { mutableStateOf(TextFieldValue(draft, TextRange(draft.length))) }
    val text = field.text
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val back = Color(look.back)
    val ink = Color(inkOn(look.back))
    // The main colour, unless it can't be read on this background
    val accent = if (androidx.core.graphics.ColorUtils.calculateContrast(look.first, look.back or (0xFF shl 24)) >= 2.5) Color(look.first) else ink

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier.fillMaxSize().background(Color(0x99060A12))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = stringResource(R.string.close), onClick = onClose)
            .safeDrawingPadding().imePadding()
    ) {
        Column(
            modifier = Modifier.padding(16.dp).fillMaxWidth()
                .clip(PanelShape)
                .background(back)
                .clickable(remember { MutableInteractionSource() }, indication = null) { focus.requestFocus() }
                .padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 22.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.ask_or_write), color = accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IconButton(onClick = { onEdit(text) }) {
                    Icon(painterResource(R.drawable.ic_tune), stringResource(R.string.change_widget), tint = ink.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
            }
            BasicTextField(
                value = field, onValueChange = { field = it },
                textStyle = TextStyle(color = ink, fontSize = 20.sp, lineHeight = 28.sp),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp, max = 220.dp).focusRequester(focus),
                decorationBox = { inner ->
                    if (text.isEmpty()) Text(stringResource(R.string.type_anything), color = ink.copy(alpha = 0.45f), fontSize = 20.sp, lineHeight = 28.sp)
                    inner()
                }
            )
            Text(if (text.isBlank()) stringResource(R.string.open) else stringResource(R.string.send_to), color = ink.copy(alpha = 0.65f), fontSize = 13.sp,
                modifier = Modifier.padding(top = 12.dp, bottom = 10.dp))
            if (apps.isEmpty()) TextButton(onClick = { onEdit(text) }) { Text(stringResource(R.string.pick_your_apps), color = accent) }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                apps.forEach { app ->
                    val name = remember(app) { Apps.name(context, app) }
                    val icon = remember(app) { Apps.icon(context, app)?.toBitmap(144, 144)?.asImageBitmap() }
                    Send(name, ink, Modifier.weight(1f), onClick = { onSend(app, text) }) {
                        if (icon != null) Image(icon, null, Modifier.size(46.dp).clip(CircleShape))
                        else Box(contentAlignment = Alignment.Center, modifier = Modifier.size(46.dp).clip(CircleShape).background(accent)) {
                            Text(name.take(1).uppercase(), color = back, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Send(stringResource(R.string.more), ink, Modifier.weight(1f), enabled = text.isNotBlank(), onClick = { onSend(null, text) }) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(46.dp).clip(CircleShape).background(ink.copy(alpha = 0.14f))) {
                        Icon(painterResource(R.drawable.ic_more), null, tint = ink)
                    }
                }
            }
        }
    }
}

@Composable
private fun Send(name: String, ink: Color, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled, onClick = onClick).padding(vertical = 6.dp)
    ) {
        icon()
        Text(name, color = ink.copy(alpha = if (enabled) 1f else 0.4f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp))
    }
}
