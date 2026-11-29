package com.deenhustle.app.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import androidx.core.content.ContextCompat
import com.deenhustle.app.core.calendar.CalendarEvent
import com.deenhustle.app.core.calendar.ExistingBlock
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.datetime.TimeZone
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Instant

/** A calendar on the phone the user can write to. */
data class PhoneCalendar(val id: Long, val name: String, val account: String)

/** A block to write: [key] is stored on the event so the app can find its own blocks again. */
data class BlockEvent(val key: String, val title: String, val description: String, val start: Instant, val end: Instant)

/**
 * Android's calendar provider: the calendars already synced to this phone. No network, no sign-in.
 * Kept thin so the sync rules are tested with a fake.
 */
interface DeviceCalendar {
    fun hasPermission(): Boolean
    fun writableCalendars(): List<PhoneCalendar>
    /** Blocks this app wrote, in any calendar, with the calendar each is in. */
    fun ownBlocks(): List<Pair<Long, ExistingBlock>>
    /** Every event instance (recurring ones expanded) in [from, to) on visible calendars. */
    fun events(from: Instant, to: Instant): List<CalendarEvent>
    fun insert(calendarId: Long, block: BlockEvent, zone: TimeZone): Long?
    fun update(eventId: Long, block: BlockEvent, zone: TimeZone)
    fun delete(eventId: Long)
}

@Singleton
class AndroidDeviceCalendar @Inject constructor(@param:ApplicationContext private val context: Context) : DeviceCalendar {
    private val resolver get() = context.contentResolver

    override fun hasPermission(): Boolean = listOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        .all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    override fun writableCalendars(): List<PhoneCalendar> {
        if (!hasPermission()) return emptyList()
        val out = mutableListOf<PhoneCalendar>()
        resolver.query(
            Calendars.CONTENT_URI,
            arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME),
            "${Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${Calendars.VISIBLE} = 1",
            arrayOf(Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
            "${Calendars.ACCOUNT_NAME}, ${Calendars.CALENDAR_DISPLAY_NAME}",
        )?.use { c -> while (c.moveToNext()) out += PhoneCalendar(c.getLong(0), c.getString(1).orEmpty(), c.getString(2).orEmpty()) }
        return out
    }

    override fun ownBlocks(): List<Pair<Long, ExistingBlock>> {
        if (!hasPermission()) return emptyList()
        val out = mutableListOf<Pair<Long, ExistingBlock>>()
        resolver.query(
            Events.CONTENT_URI,
            arrayOf(Events._ID, Events.CALENDAR_ID, Events.CUSTOM_APP_URI, Events.DTSTART, Events.DTEND, Events.TITLE),
            "${Events.CUSTOM_APP_PACKAGE} = ? AND ${Events.DELETED} = 0",
            arrayOf(context.packageName),
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val key = c.getString(2) ?: continue
                out += c.getLong(1) to ExistingBlock(
                    c.getLong(0), key, Instant.fromEpochMilliseconds(c.getLong(3)), Instant.fromEpochMilliseconds(c.getLong(4)), c.getString(5).orEmpty(),
                )
            }
        }
        return out
    }

    override fun events(from: Instant, to: Instant): List<CalendarEvent> {
        if (!hasPermission()) return emptyList()
        val uri = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from.toEpochMilliseconds())
            ContentUris.appendId(it, to.toEpochMilliseconds())
        }.build()
        val out = mutableListOf<CalendarEvent>()
        resolver.query(
            uri,
            arrayOf(Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.AVAILABILITY, Instances.SELF_ATTENDEE_STATUS),
            "${Instances.VISIBLE} = 1",
            null,
            "${Instances.BEGIN} ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                out += CalendarEvent(
                    eventId = c.getLong(0),
                    title = c.getString(1).orEmpty(),
                    start = Instant.fromEpochMilliseconds(c.getLong(2)),
                    end = Instant.fromEpochMilliseconds(c.getLong(3)),
                    allDay = c.getInt(4) == 1,
                    free = c.getInt(5) == Events.AVAILABILITY_FREE,
                    declined = c.getInt(6) == android.provider.CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED,
                )
            }
        }
        return out
    }

    private fun values(block: BlockEvent, zone: TimeZone) = ContentValues().apply {
        put(Events.TITLE, block.title)
        put(Events.DESCRIPTION, block.description)
        put(Events.DTSTART, block.start.toEpochMilliseconds())
        put(Events.DTEND, block.end.toEpochMilliseconds())
        put(Events.EVENT_TIMEZONE, zone.id)
        put(Events.AVAILABILITY, Events.AVAILABILITY_BUSY)
        put(Events.HAS_ALARM, 0) // the adhan is the reminder; no extra calendar pings
        put(Events.CUSTOM_APP_PACKAGE, context.packageName)
        put(Events.CUSTOM_APP_URI, block.key)
    }

    override fun insert(calendarId: Long, block: BlockEvent, zone: TimeZone): Long? {
        val v = values(block, zone).apply { put(Events.CALENDAR_ID, calendarId) }
        return resolver.insert(Events.CONTENT_URI, v)?.let { ContentUris.parseId(it) }
    }

    override fun update(eventId: Long, block: BlockEvent, zone: TimeZone) {
        resolver.update(ContentUris.withAppendedId(Events.CONTENT_URI, eventId), values(block, zone), null, null)
    }

    override fun delete(eventId: Long) {
        resolver.delete(ContentUris.withAppendedId(Events.CONTENT_URI, eventId), null, null)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DeviceCalendarModule {
    @Binds abstract fun bind(impl: AndroidDeviceCalendar): DeviceCalendar
}
