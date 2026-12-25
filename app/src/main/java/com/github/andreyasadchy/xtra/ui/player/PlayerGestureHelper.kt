 package com.github.andreyasadchy.xtra.ui.player
 
 import android.content.Context
 import android.provider.Settings
 import android.view.WindowManager
 
 /**
  * Reads the screen brightness and formats durations for the player gestures.
  * Extracted from PlayerFragment to improve code organization and testability.
  */
 class PlayerGestureHelper(private val context: Context) {
 
     /**
      * Gets the current screen brightness as a float between 0.0 and 1.0
      * @param windowAttributes The current window attributes
      * @return Brightness value between 0.0 and 1.0
      */
     fun getCurrentBrightness(windowAttributes: WindowManager.LayoutParams): Float {
         return if (windowAttributes.screenBrightness < 0) {
             try {
                 Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
             } catch (e: Settings.SettingNotFoundException) {
                 0.5f
             }
         } else {
             windowAttributes.screenBrightness
         }
     }
 
     /**
      * Formats a duration in milliseconds to a human-readable string (HH:MM:SS or MM:SS)
      * @param durationMs Duration in milliseconds
      * @return Formatted string
      */
     fun formatDuration(durationMs: Long): String {
         val totalSeconds = durationMs / 1000
         val hours = totalSeconds / 3600
         val minutes = (totalSeconds % 3600) / 60
         val seconds = totalSeconds % 60
         
         return if (hours > 0) {
             String.format("%d:%02d:%02d", hours, minutes, seconds)
         } else {
             String.format("%d:%02d", minutes, seconds)
         }
     }
 }
