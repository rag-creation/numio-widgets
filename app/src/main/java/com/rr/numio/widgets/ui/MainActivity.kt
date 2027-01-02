package com.rr.numio.widgets.ui

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import android.widget.Toast
import android.content.ActivityNotFoundException
import android.net.Uri
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.rr.numio.widgets.draw.inkOn
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rr.numio.widgets.BuildConfig
import com.rr.numio.widgets.Kind
import com.rr.numio.widgets.Look
import com.rr.numio.widgets.LookStore
import com.rr.numio.widgets.Photos
import com.rr.numio.widgets.R
import com.rr.numio.widgets.WidgetUpdater
import java.time.LocalDate

class MainActivity : AppActivity() {

    private var resumes by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = applicationContext
        WidgetUpdater.later { Photos.tidy(app) }
        setContent {
            WidgetsTheme {
                var about by rememberSaveable { mutableStateOf(false) }
                if (about) {
                    BackHandler { about = false }
                    About(onBack = { about = false }) { ThemeChoice.set(this, it); recreate() }
                } else Home(resumes, onAbout = { about = true })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumes++                              // read the placed widgets again
        WidgetUpdater.updateAllAsync(this)     // also restarts the minute tick after a force stop
    }
}

private data class Placed(val id: Int, val look: Look, val shape: Shape)

private fun placed(c: Context): List<Placed> = Kind.entries.flatMap { kind ->
    WidgetUpdater.ids(c, kind).map { Placed(it, LookStore.get(c, it) ?: Look.default(kind), placedShape(c, it, kind)) }
}

@Composable
private fun Home(resumes: Int, onAbout: () -> Unit) {
    val context = LocalContext.current
    val minute = rememberMinute()
    // Checked again each minute too, for a widget added while the app stays open
    val mine = remember(resumes, minute) { placed(context) }
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    val group = Group.entries[chosen]
    val wall = rememberLazyStaggeredGridState()
    LaunchedEffect(chosen) { wall.scrollToItem(0) }

    // A tablet, or a phone on its side, shows more beside each other instead of making everything huge
    val screen = LocalConfiguration.current
    val broad = screen.screenWidthDp >= 600
    val low = broad && screen.screenHeightDp < 520

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).besideCamera().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = if (low) 8.dp else 0.dp)) {
            Text(stringResource(R.string.widgets), fontFamily = Serif, fontSize = if (low) 32.sp else 38.sp, color = MaterialTheme.colorScheme.onBackground,
                modifier = (if (low) Modifier else Modifier.weight(1f)).semantics { heading() })
            if (low) Tabs(Group.entries.map { stringResource(it.label) }, chosen, Modifier.weight(1f)) { chosen = it }
            IconButton(onClick = onAbout) {
                Icon(painterResource(R.drawable.ic_info), stringResource(R.string.about), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!low) Tabs(Group.entries.map { stringResource(it.label) }, chosen, Modifier.padding(top = 8.dp, bottom = 12.dp)) { chosen = it }

        val bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val more = @Composable {
            Text(stringResource(R.string.home_more), fontSize = 14.sp, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 16.dp))
        }
        if (group == Group.BEST && broad) LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed((screen.screenWidthDp / 330).coerceIn(2, 3)),
            state = wall,
            contentPadding = PaddingValues(bottom = bottom),
            verticalItemSpacing = GAP,
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "heroes", span = StaggeredGridItemSpan.FullLine) { Heroes(minute, if (low) 250.dp else 340.dp) }
            if (mine.isNotEmpty()) item(key = "mine", span = StaggeredGridItemSpan.FullLine) { Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { Mine(mine, minute) } }
            items(Showcase.blocks, key = { it.shows[0].key }) { BlockOf(it, minute, Modifier.padding(horizontal = 16.dp)) }
            item(key = "more", span = StaggeredGridItemSpan.FullLine) { more() }
        } else if (group == Group.BEST) LazyColumn(
            contentPadding = PaddingValues(bottom = bottom), verticalArrangement = Arrangement.spacedBy(GAP), modifier = Modifier.fillMaxSize()
        ) {
            item(key = "heroes") { Heroes(minute) }
            if (mine.isNotEmpty()) item(key = "mine") { Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { Mine(mine, minute) } }
            items(Showcase.blocks, key = { it.shows[0].key }) { BlockOf(it, minute, Modifier.padding(horizontal = 16.dp)) }
            item(key = "more") { more() }
        } else LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed((screen.screenWidthDp / 270).coerceIn(2, 4)),
            state = wall,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottom),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalItemSpacing = 16.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            items(Showcase.of(group), key = { it.key },
                span = { if (it.look.kind.wide && !broad) StaggeredGridItemSpan.FullLine else StaggeredGridItemSpan.SingleLane }) { show ->
                Column {
                    Tile(show, minute, Modifier.fillMaxWidth())
                    Text(Showcase.name(show.look), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 4.dp))
                }
            }
        }
    }
}

private val GAP = 14.dp

/** With the phone on its side, the camera and the buttons of the phone are at the side. */
@Composable
private fun Modifier.besideCamera() = windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))

private fun choose(context: Context, look: Look) =
    context.startActivity(Intent(context, EditActivity::class.java).putExtra(EditActivity.NEW, look.toJson()))

@Composable
private fun Tile(show: Show, minute: Long, modifier: Modifier = Modifier, size: Int = 420) {
    val context = LocalContext.current
    if (show.look.kind == Kind.ASK) return AskTile(show, minute, modifier) { choose(context, show.look) }
    WidgetPreview(show.look, minute, Showcase.name(show.look),
        modifier.clip(RoundedCornerShape(26.dp)).clickable(onClickLabel = stringResource(R.string.choose)) { choose(context, show.look) }, Shape(show.ratio), show.behind, size = size)
}

/** The Ask bar says little by itself, so it gets a heading and a line about what it does. */
@Composable
private fun AskTile(show: Show, minute: Long, modifier: Modifier, onClick: () -> Unit) {
    val back = show.behind ?: Color(Look.CREAM)
    val ink = Color(inkOn(back.toArgb()))
    Column(modifier.clip(RoundedCornerShape(26.dp)).background(back).clickable(onClickLabel = stringResource(R.string.choose), onClick = onClick).padding(18.dp)) {
        Text(if (show.look.style == "leaf") stringResource(R.string.ask_write_down) else stringResource(R.string.ask_anything), fontFamily = Serif, fontSize = 30.sp, lineHeight = 34.sp, color = ink)
        Text(stringResource(R.string.ask_send), fontSize = 15.sp, color = ink.copy(alpha = 0.78f), modifier = Modifier.padding(top = 2.dp, bottom = 14.dp))
        // As high as the bar itself, so there is no empty space around it
        WidgetPreview(show.look, minute, Showcase.name(show.look), Modifier.fillMaxWidth(), Shape(5.6f), behind = null, size = 560)
    }
}

@Composable
private fun BlockOf(block: Block, minute: Long, modifier: Modifier) {
    when (block) {
        is Block.Wide -> Tile(block.show, minute, modifier.fillMaxWidth())
        is Block.Row -> Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
            block.shows.forEach { Tile(it, minute, Modifier.weight(1f)) }
        }
        is Block.Side -> BoxWithConstraints(modifier.fillMaxWidth()) {
            // The two small ones together are exactly as tall as the big one
            val r = block.big.ratio
            val small = (maxWidth - GAP * (1 + r)) / (1 + 2 * r)
            val big = maxWidth - GAP - small
            Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
                val pair = @Composable {
                    Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
                        Tile(block.top, minute, Modifier.width(small)); Tile(block.bottom, minute, Modifier.width(small))
                    }
                }
                if (!block.left) pair()
                Tile(block.big, minute, Modifier.width(big), size = 560)
                if (block.left) pair()
            }
        }
    }
}

/** The big ones at the top. A different one comes first each day, the others are a swipe away. With a [width] there are several beside each other. */
@Composable
private fun Heroes(minute: Long, width: Dp? = null) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val list = remember(today) {
        val turned = Showcase.heroes.indices.map { Showcase.heroes[Math.floorMod(today.toEpochDay() + it, Showcase.heroes.size.toLong()).toInt()] }
        // In the days around Christmas the star hangs in front
        if (today.monthValue == 12 && today.dayOfMonth in 18..28) turned.sortedByDescending { it.show.look.kind == Kind.STAR } else turned
    }
    val pager = rememberPagerState { list.size }
    // A narrow card needs all its room for the words, also with bigger text
    val narrow = width != null && width < 300.dp
    val left = if (narrow) 22.dp else 34.dp
    val right = if (narrow) 12.dp else 26.dp
    HorizontalPager(pager, contentPadding = PaddingValues(start = 16.dp, end = 44.dp), pageSize = if (width == null) PageSize.Fill else PageSize.Fixed(width), pageSpacing = GAP, verticalAlignment = Alignment.Top) { page ->
        val hero = list[page]
        val ink = Color(inkOn(hero.back.toArgb()))
        Column(
            Modifier.fillMaxWidth().clip(HeroShape)
                .background(hero.back).clickable(onClickLabel = stringResource(R.string.choose)) { choose(context, hero.show.look) }
        ) {
            // Only the one that is looked at moves
            val turn = if (hero.sways && pager.settledPage == page) {
                val sway = rememberInfiniteTransition(label = "sway")
                sway.animateFloat(-2.6f, 2.6f, infiniteRepeatable(tween(2600, easing = EaseInOutSine), RepeatMode.Reverse), label = "sway").value
            } else 0f
            WidgetPreview(hero.show.look, minute, stringResource(hero.title),
                Modifier.padding(horizontal = 26.dp).padding(top = if (hero.sways) 0.dp else 26.dp, bottom = if (hero.sways) 26.dp else 0.dp).fillMaxWidth()
                    .graphicsLayer { rotationZ = turn; transformOrigin = TransformOrigin(0.5f, 0f) },
                Shape(hero.show.ratio), behind = null, size = 720)
            Text(stringResource(hero.title), fontFamily = Serif, fontSize = if (narrow) 20.sp else 27.sp, lineHeight = if (narrow) 25.sp else 30.sp, maxLines = if (width == null) Int.MAX_VALUE else 1, overflow = TextOverflow.Ellipsis, color = ink, modifier = Modifier.padding(start = left, end = right, top = if (narrow) 8.dp else 14.dp))
            Text(stringResource(hero.about), fontSize = 14.sp, color = ink.copy(alpha = 0.72f), lineHeight = 18.sp, minLines = if (narrow) 2 else 1, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = left, end = right, top = 4.dp, bottom = if (narrow) 16.dp else 24.dp))
        }
    }
}

/** The widgets that are on the home screen now, in the shape they have there. */
@Composable
private fun Mine(mine: List<Placed>, minute: Long) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxWidth().clip(PanelShape)
            .background(MaterialTheme.colorScheme.surfaceVariant).padding(vertical = 16.dp)
    ) {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.on_your_home_screen), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).semantics { heading() })
            Text(stringResource(R.string.tap_to_change), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp).height(124.dp)
        ) {
            items(mine, key = { it.id }) { p ->
                // Low and wide ones, like the Ask bar, are kept narrow enough to see the next one
                val size = if (p.shape.ratio > 2f) Modifier.height((250 / p.shape.ratio).dp) else Modifier.height(124.dp)
                WidgetPreview(p.look, minute, stringResource(R.string.change_this, Showcase.name(p.look)),
                    size.clip(RoundedCornerShape(12.dp)).clickable {
                        context.startActivity(
                            Intent(context, EditActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, p.id)
                        )
                    }, p.shape, pad = 6.dp)
            }
        }
    }
}

private const val SOURCE = "https://github.com/rag-creation/numio-widgets"

/** Opens a page in the browser. The app itself never goes online. */
private fun open(context: Context, address: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, address.removePrefix("https://"), Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun About(onBack: () -> Unit, onTheme: (String) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).besideCamera().statusBarsPadding().verticalScroll(rememberScrollState())) {
        Box(Modifier.padding(8.dp)) { BackButton(onBack) }
        Image(
            painterResource(if (isSystemInDarkTheme()) R.drawable.numio_wordmark_on_dark else R.drawable.numio_wordmark_on_light),
            contentDescription = "Numio", modifier = Modifier.padding(start = 24.dp, top = 6.dp).height(44.dp)
        )
        Text(stringResource(R.string.about_title), fontFamily = Serif, fontSize = 32.sp, lineHeight = 38.sp, color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 18.dp).semantics { heading() })
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel(color = NIGHT) {
                val theme = remember { ThemeChoice.get(context) }
                Choice(stringResource(R.string.theme), listOf(ThemeChoice.PHONE to R.string.same_as_phone, ThemeChoice.LIGHT to R.string.theme_light, ThemeChoice.DARK to R.string.theme_dark), theme) {
                    if (it != theme) onTheme(it)
                }
                // Since Android 13 the phone itself can give each app its own language
                if (Build.VERSION.SDK_INT >= 33) Column {
                    Title(stringResource(R.string.language))
                    PanelButton(stringResource(R.string.language_name)) {
                        try {
                            context.startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                        } catch (_: ActivityNotFoundException) {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                        }
                    }
                }
            }
            LinkTile(stringResource(R.string.about_issue), stringResource(R.string.about_issue_text), BRICK) { open(context, "$SOURCE/issues") }
            LinkTile(stringResource(R.string.about_source), stringResource(R.string.about_source_text), FOREST) { open(context, SOURCE) }
            Fact(stringResource(R.string.about_private), stringResource(R.string.about_private_text), COBALT)
            Fact(stringResource(R.string.about_battery), stringResource(R.string.about_battery_text), PLUM)
            Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), fontSize = 13.sp, lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp, top = 6.dp, bottom = 28.dp))
        }
    }
}

@Composable
private fun Heading(text: String) = Text(text, fontFamily = Serif, fontSize = 24.sp, lineHeight = 28.sp, color = MaterialTheme.colorScheme.onBackground)

@Composable
private fun Fact(title: String, text: String, color: Color) = Panel(color = color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Heading(title)
        Text(text, fontSize = 15.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onBackground)
    }
}

/** A whole panel to tap, with an arrow that points out of the app. */
@Composable
private fun LinkTile(title: String, text: String, color: Color, onClick: () -> Unit) =
    Panel(Modifier.clip(PanelShape).clickable(onClickLabel = stringResource(R.string.open_in_browser), role = Role.Button, onClick = onClick), color) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Heading(title)
                Text(text, fontSize = 15.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onBackground)
            }
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)) {
                Icon(painterResource(R.drawable.ic_out), null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
            }
        }
    }
