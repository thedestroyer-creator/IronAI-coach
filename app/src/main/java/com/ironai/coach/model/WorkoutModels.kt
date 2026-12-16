package com.ironai.coach.model

import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class ExerciseDef(
    val id: String,
    val name: String,
    val muscle: String,
    val sets: Int,
    val minReps: Int,
    val maxReps: Int,
    val targetRpe: Double,
    val restSeconds: Int,
    val stepKg: Double,
    val baseWeightKg: Double,
    val isCompound: Boolean = false,
    val isQ3Priority: Boolean = false
)

data class DayPlan(
    val id: String,
    val shortLabel: String,
    val title: String,
    val exercises: List<ExerciseDef>
)

data class LoggedSet(
    val weightKg: Double,
    val reps: Int,
    val rpe: Double
)

data class ExerciseSession(
    val week: Int,
    val date: String,
    val sets: List<LoggedSet>
)

enum class WeekType { ACCUMULATION, OVERREACH, DELOAD, PEAK_TEST }

data class WeekMeta(
    val week: Int,
    val quarter: String,
    val type: WeekType,
    val dateRangeLabel: String,
    val description: String
)

object ProgramCatalog {
    val DELOAD_WEEKS = setOf(5, 10, 15, 20, 25, 30, 35, 40, 45, 51, 52)
    val OVERREACH_WEEKS = setOf(4, 9, 14, 19, 24, 29, 34, 39, 44, 48)
    val PEAK_WEEKS = setOf(49, 50)
    private val DATE_FMT = DateTimeFormatter.ofPattern("MMM d")

    fun getWeekMeta(week: Int, forceDeload: Boolean, startDateIso: String = "2026-12-21"): WeekMeta {
        val start = try { LocalDate.parse(startDateIso) } catch (_: Exception) { LocalDate.of(2026, 12, 21) }
        val wkStart = start.plusWeeks((week - 1).toLong())
        val wkEnd = wkStart.plusDays(6)
        val rangeLabel = "${wkStart.format(DATE_FMT)} - ${wkEnd.format(DATE_FMT)}"

        val quarter = when (week) {
            in 1..12 -> "Q1: Hypertrophy Base"
            in 13..24 -> "Q2: Powerbuilding"
            in 25..36 -> "Q3: Intensification"
            in 37..48 -> "Q4: Aesthetic Polish"
            else -> "Peak & Reset"
        }
        return when {
            forceDeload || week in DELOAD_WEEKS -> WeekMeta(
                week, quarter, WeekType.DELOAD, rangeLabel,
                "Deload Active: Cut working sets by 50%, stop at RPE 6.0 (4 RIR)."
            )
            week in PEAK_WEEKS -> WeekMeta(
                week, quarter, WeekType.PEAK_TEST, rangeLabel,
                "Peak Week: Work up to 1-3RM PRs on Squat, Bench, Deadlift, OHP."
            )
            week in OVERREACH_WEEKS -> WeekMeta(
                week, quarter, WeekType.OVERREACH, rangeLabel,
                "Overreach Week: Push final hard week before deload (0-1 RIR)."
            )
            else -> WeekMeta(
                week, quarter, WeekType.ACCUMULATION, rangeLabel,
                "Double Progression: Hit top of rep range on all sets -> AI adds weight."
            )
        }
    }

    /** Adapts rep ranges and Q3 specialization sets automatically for the 1-year macrocycle. */
    fun adaptForWeek(ex: ExerciseDef, week: Int): ExerciseDef {
        if (!ex.isCompound) {
            val extraSet = if (week in 25..36 && ex.isQ3Priority) 1 else 0
            return ex.copy(sets = ex.sets + extraSet)
        }
        return when (week) {
            in 1..12 -> ex.copy(minReps = 6, maxReps = 8)
            in 13..24 -> ex
            in 25..36 -> ex.copy(
                minReps = 3,
                maxReps = 5,
                sets = ex.sets + (if (ex.isQ3Priority) 1 else 0),
                targetRpe = 8.5
            )
            in 37..48 -> ex.copy(minReps = 6, maxReps = 8)
            else -> ex.copy(minReps = 1, maxReps = 3, targetRpe = 9.0)
        }
    }

    val days = listOf(
        DayPlan(
            id = "d1",
            shortLabel = "D1 Upper",
            title = "Day 1 - Upper (Power)",
            exercises = listOf(
                ExerciseDef("bench", "Flat Barbell Bench Press", "Overall Chest", 4, 4, 6, 8.0, 180, 2.5, 75.0, isCompound = true),
                ExerciseDef("tbar", "Chest-Supported T-Bar Row", "Mid-Back Thickness", 4, 6, 8, 8.0, 150, 2.5, 60.0, isCompound = true, isQ3Priority = true),
                ExerciseDef("inc_db", "30-Deg Incline DB Press", "Upper Chest", 3, 8, 10, 8.5, 120, 2.5, 25.0, isQ3Priority = true),
                ExerciseDef("pullup", "Weighted Pull-Ups / Pulldown", "Lat Width", 3, 6, 8, 8.5, 120, 2.5, 65.0, isCompound = true),
                ExerciseDef("ohp", "Barbell / DB Overhead Press", "Shoulders", 3, 6, 8, 8.0, 150, 2.5, 45.0, isCompound = true),
                ExerciseDef("facepull", "Cable Face Pulls / Rear Fly", "Rear Delts", 3, 12, 15, 9.0, 75, 2.5, 20.0),
                ExerciseDef("ez_curl", "EZ-Bar Curl", "Biceps", 3, 8, 10, 9.0, 60, 2.5, 30.0),
                ExerciseDef("oh_tri", "Overhead Cable Tricep Ext.", "Triceps Long Head", 3, 10, 12, 9.0, 75, 2.5, 25.0)
            )
        ),
        DayPlan(
            id = "d2",
            shortLabel = "D2 Lower",
            title = "Day 2 - Lower (Power + Abs #1)",
            exercises = listOf(
                ExerciseDef("squat", "Barbell Back Squat", "Quads / Legs", 4, 4, 6, 8.0, 180, 5.0, 90.0, isCompound = true, isQ3Priority = true),
                ExerciseDef("rdl", "Barbell Romanian Deadlift", "Hams / Lower Back", 3, 6, 8, 8.0, 150, 5.0, 100.0, isCompound = true),
                ExerciseDef("pendulum", "Pendulum Squat / Leg Press", "Thigh Thickness", 3, 10, 12, 8.5, 120, 5.0, 80.0, isQ3Priority = true),
                ExerciseDef("seat_curl", "Seated Leg Curl", "Hamstrings", 3, 10, 12, 9.0, 90, 2.5, 45.0),
                ExerciseDef("stand_calf", "Standing Calf Raise", "Calves", 4, 10, 12, 9.0, 75, 5.0, 60.0),
                ExerciseDef("hang_leg", "Hanging Leg Raises", "Abs #1 (Lower)", 3, 10, 15, 9.0, 75, 2.5, 0.0)
            )
        ),
        DayPlan(
            id = "d4",
            shortLabel = "D4 Push",
            title = "Day 4 - Push (Hypertrophy)",
            exercises = listOf(
                ExerciseDef("inc_bb", "30-Deg Incline Barbell Press", "Upper Chest", 4, 8, 10, 8.5, 120, 2.5, 65.0, isCompound = true, isQ3Priority = true),
                ExerciseDef("db_press", "Seated DB Shoulder Press", "Front / Side Delts", 3, 8, 10, 8.5, 120, 2.5, 22.5),
                ExerciseDef("low_fly", "Low-to-High Cable Fly", "Upper/Inner Chest", 3, 12, 15, 9.0, 75, 2.5, 15.0),
                ExerciseDef("lat_raise", "Cable Lateral Raise", "Lateral Delts", 4, 12, 15, 9.5, 60, 1.25, 10.0),
                ExerciseDef("skull", "EZ-Bar Skullcrushers", "Triceps Long Head", 3, 10, 12, 9.0, 75, 2.5, 27.5),
                ExerciseDef("pushdown", "Rope Tricep Pushdowns", "Triceps", 3, 12, 15, 9.5, 60, 2.5, 25.0),
                ExerciseDef("rev_curl", "Reverse-Grip EZ-Bar Curl", "Forearms", 3, 12, 15, 9.0, 60, 2.5, 20.0)
            )
        ),
        DayPlan(
            id = "d5",
            shortLabel = "D5 Pull",
            title = "Day 5 - Pull (Hypertrophy + Abs #2)",
            exercises = listOf(
                ExerciseDef("deadlift", "Conventional Deadlift", "Lower Back / Traps", 3, 3, 5, 8.0, 180, 5.0, 140.0, isCompound = true),
                ExerciseDef("pulldown", "Wide-Grip Lat Pulldown", "Lat Width", 4, 10, 12, 8.5, 90, 2.5, 60.0),
                ExerciseDef("db_row", "Single-Arm DB / Seated Row", "Back Thickness", 4, 10, 12, 8.5, 90, 2.5, 32.5, isQ3Priority = true),
                ExerciseDef("rev_pec", "Reverse Pec Deck", "Rear Delts", 4, 12, 15, 9.5, 60, 2.5, 35.0),
                ExerciseDef("inc_curl", "Incline Dumbbell Curl", "Biceps Peak", 3, 10, 12, 9.0, 75, 2.5, 12.5),
                ExerciseDef("hammer", "Hammer Curl", "Biceps & Forearms", 3, 10, 12, 9.0, 60, 2.5, 15.0),
                ExerciseDef("cable_crunch", "Weighted Cable Crunch", "Abs #2 (Upper/Mid)", 3, 12, 15, 9.0, 60, 2.5, 40.0)
            )
        ),
        DayPlan(
            id = "d6",
            shortLabel = "D6 Legs",
            title = "Day 6 - Legs (Hypertrophy + Abs #3)",
            exercises = listOf(
                ExerciseDef("hack", "Hack Squat / Pause Squat", "Quads Sweep", 4, 8, 10, 8.5, 150, 5.0, 85.0, isCompound = true, isQ3Priority = true),
                ExerciseDef("ly_curl", "Lying Leg Curl", "Hamstrings", 3, 10, 12, 9.0, 90, 2.5, 40.0),
                ExerciseDef("bss", "Bulgarian Split Squat", "Quads / Glutes", 3, 10, 12, 8.5, 90, 2.5, 20.0),
                ExerciseDef("leg_ext", "Leg Extension", "Quad Definition", 3, 12, 15, 9.5, 60, 5.0, 55.0),
                ExerciseDef("seat_calf", "Seated + Leg Press Calf Raise", "Calves", 6, 12, 20, 9.5, 60, 5.0, 40.0),
                ExerciseDef("wrist", "Barbell Wrist Curls", "Forearms", 3, 15, 20, 9.0, 60, 2.5, 20.0),
                ExerciseDef("dec_crunch", "Decline Crunch / Ab Wheel", "Abs #3 (Full Core)", 3, 12, 15, 9.0, 60, 2.5, 10.0)
            )
        )
    )
}
