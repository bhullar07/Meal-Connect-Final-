package com.example.mealconnect.domain;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * ScheduleManager
 *
 * Determines whether today is a valid pickup day.
 * Rule: Pickup day is EVERY MONDAY (weekly, not bi-weekly).
 */
public class ScheduleManager {

    /**
     * Returns true if today is Monday.
     *
     * @return true if today is Monday, false otherwise.
     */
    public static boolean isPickupDay() {
        Calendar calendar = Calendar.getInstance(TimeZone.getDefault());
        int dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK);

        return dayOfWeek == Calendar.MONDAY;
    }
}
