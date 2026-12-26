package com.pocketworld.app.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.widget.Toast
import com.pocketworld.app.R
import com.pocketworld.app.data.model.PlaceEntity
import com.pocketworld.app.util.Formatters

/** Implicit intents: share, directions, call, website and calendar. */
object IntentHelper {

    fun sharePlace(context: Context, place: PlaceEntity, rating: Double?) {
        val text = buildString {
            append("📍 ").append(place.name).append('\n')
            if (rating != null && rating > 0) append("★ ").append(Formatters.rating(context, rating)).append(" · ")
            append(context.getString(place.categoryEnum.titleRes)).append('\n')
            place.eventStart?.let { append("🗓 ").append(Formatters.eventDate(context, it)).append('\n') }
            append(place.address).append('\n')
            append("https://maps.google.com/?q=${place.latitude},${place.longitude}")
            append("\n\n").append(context.getString(R.string.share_footer))
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, place.name)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_chooser)))
    }

    /** Opens the browser if Google Maps is not installed. */
    fun openDirections(context: Context, place: PlaceEntity) {
        val navUri = Uri.parse("google.navigation:q=${place.latitude},${place.longitude}&mode=w")
        val mapsIntent = Intent(Intent.ACTION_VIEW, navUri).setPackage("com.google.android.apps.maps")
        try {
            context.startActivity(mapsIntent)
        } catch (e: Exception) { // Google Maps not installed
            val web = Uri.parse(
                "https://www.google.com/maps/dir/?api=1&destination=${place.latitude},${place.longitude}&travelmode=walking"
            )
            safeStart(context, Intent(Intent.ACTION_VIEW, web))
        }
    }

    fun dial(context: Context, phone: String) {
        safeStart(context, Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))
    }

    fun openWebsite(context: Context, url: String) {
        val fixed = if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) url else "https://$url"
        safeStart(context, Intent(Intent.ACTION_VIEW, Uri.parse(fixed).normalizeScheme()))
    }

    fun addToCalendar(context: Context, place: PlaceEntity) {
        val start = place.eventStart ?: return
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, place.name)
            putExtra(CalendarContract.Events.EVENT_LOCATION, place.address)
            putExtra(CalendarContract.Events.DESCRIPTION, place.description)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, place.eventEnd ?: (start + 2 * 60 * 60 * 1000))
        }
        safeStart(context, intent)
    }

    /** Shows a message if there is no app for the intent */
    private fun safeStart(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (e: Exception) { // some phones throw SecurityException
            Toast.makeText(context, R.string.no_app_found, Toast.LENGTH_SHORT).show()
        }
    }
}
