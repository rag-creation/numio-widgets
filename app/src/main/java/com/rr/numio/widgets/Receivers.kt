package com.rr.numio.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle

/** Shared behaviour of the widgets. The launcher needs one class per widget. */
abstract class NumioWidget : AppWidgetProvider() {

    private fun refresh(c: Context) {
        val pending = goAsync()
        WidgetUpdater.updateAllAsync(c) { pending?.finish() }
    }

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = refresh(c)

    // Resized
    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: Bundle) = refresh(c)

    override fun onDeleted(c: Context, ids: IntArray) = LookStore.remove(c, ids)

    // Last one removed: this also stops the minute tick if no widgets are left
    override fun onDisabled(c: Context) = refresh(c)

    override fun onRestored(c: Context, old: IntArray, new: IntArray) = LookStore.move(c, old, new)
}

class PosterWidget : NumioWidget()
class TypeWidget : NumioWidget()
class ClockWidget : NumioWidget()
class BatteryWidget : NumioWidget()
class MoonWidget : NumioWidget()
class YearWidget : NumioWidget()
class DateWidget : NumioWidget()
class StarWidget : NumioWidget()
class CountdownWidget : NumioWidget()
class PhotoWidget : NumioWidget()
class QuoteWidget : NumioWidget()
class MuteWidget : NumioWidget()
class CameraWidget : NumioWidget()
class TorchWidget : NumioWidget()
class AlarmWidget : NumioWidget()
class CalcWidget : NumioWidget() {
    override fun onDeleted(c: Context, ids: IntArray) {
        super.onDeleted(c, ids)
        CalcStore.remove(c, ids)
    }
}
class DiceWidget : NumioWidget() {
    override fun onDeleted(c: Context, ids: IntArray) {
        super.onDeleted(c, ids)
        DiceStore.remove(c, ids)
    }
}
class TideWidget : NumioWidget()
class AskWidget : NumioWidget()

/** The Mute widget was tapped. */
class MuteReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val look = LookStore.get(c, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)) ?: Look.default(Kind.MUTE)
        Sound.toggle(c, look.action)
        WidgetUpdater.showSwitches(c)
    }
}

/** The Flashlight widget was tapped. */
class TorchReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        // The light may need a moment, so this isn't over when the function is
        val pending: PendingResult? = goAsync()
        Torch.toggle(c) { pending?.finish() }
    }
}

/** A dice was tapped. */
class DiceReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        // Over right away: until then, Android holds back every other tap and the minute
        Dice.roll(c, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0))
    }
}

/** A key of a calculator was pressed. */
class CalcReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        val key = intent.getStringExtra(KEY) ?: return
        CalcStore.save(c, id, CalcStore.get(c, id).press(key))
        WidgetUpdater.showCalc(c, id)
    }

    companion object {
        const val KEY = "key"
    }
}

/** Every minute, and when the clock, time zone or next alarm changes. */
class TickReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val pending = goAsync()
        WidgetUpdater.updateAllAsync(c, tick = intent.action == TICK) { pending?.finish() }
    }

    companion object {
        const val TICK = "com.rr.numio.widgets.TICK"
    }
}

/** A widget was placed from inside the app: give it the design that was tapped. */
class PinnedReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)
        val look = Look.fromJson(intent.getStringExtra(LOOK)) ?: return
        // The editor may have saved a look already; that one wins
        if (id == 0 || LookStore.get(c, id) != null) return
        LookStore.save(c, id, look)
        val pending = goAsync()
        WidgetUpdater.updateAllAsync(c) { pending?.finish() }
    }

    companion object {
        const val LOOK = "look"
    }
}
