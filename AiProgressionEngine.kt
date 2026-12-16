package com.ironai.coach.coach

import com.ironai.coach.model.ExerciseDef
import com.ironai.coach.model.ExerciseSession
import com.ironai.coach.model.ProgramCatalog
import com.ironai.coach.model.WeekType
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class CoachStatus { NORMAL, LEVEL_UP, DELOAD }

data class CoachRecommendation(
    val targetWeightKg: Double,
    val targetReps: Int,
    val targetSets: Int,
    val targetRpe: Double,
    val status: CoachStatus,
    val reason: String
)

object AiProgressionEngine {

    private fun roundTo2_5(value: Double): Double {
        return max(0.0, (value / 2.5).roundToInt() * 2.5)
    }

    fun recommend(
        rawExercise: ExerciseDef,
        currentWeek: Int,
        forceDeload: Boolean,
        history: List<ExerciseSession>
    ): CoachRecommendation {
        val exercise = ProgramCatalog.adaptForWeek(rawExercise, currentWeek)
        val meta = ProgramCatalog.getWeekMeta(currentWeek, forceDeload)
        val isDeload = meta.type == WeekType.DELOAD
        val targetSets = if (isDeload) max(1, (exercise.sets * 0.5).roundToInt()) else exercise.sets
        val targetRpe = if (isDeload) 6.0 else exercise.targetRpe

        val completed = history.filter { it.week < currentWeek && it.sets.isNotEmpty() }
            .sortedBy { it.week }

        if (completed.isEmpty()) {
            val w = if (isDeload) roundTo2_5(exercise.baseWeightKg * 0.8) else exercise.baseWeightKg
            return CoachRecommendation(
                targetWeightKg = w,
                targetReps = exercise.minReps,
                targetSets = targetSets,
                targetRpe = targetRpe,
                status = if (isDeload) CoachStatus.DELOAD else CoachStatus.NORMAL,
                reason = if (isDeload) "Deload week: 50% sets @ RPE 6.0" else "Baseline target - log sets to unlock AI coaching"
            )
        }

        val last = completed.last()
        val lastMaxW = last.sets.maxOf { it.weightKg }
        val lastAvgR = last.sets.map { it.reps }.average()
        val lastAvgRpe = last.sets.map { it.rpe }.average()

        if (isDeload) {
            return CoachRecommendation(
                targetWeightKg = roundTo2_5(lastMaxW * 0.85),
                targetReps = exercise.minReps,
                targetSets = targetSets,
                targetRpe = 6.0,
                status = CoachStatus.DELOAD,
                reason = "Scheduled Deload: -15% load, 50% volume @ RPE 6.0"
            )
        }

        if (completed.size >= 3) {
            val s1 = completed[completed.size - 3]
            val s2 = completed[completed.size - 2]
            val s3 = completed[completed.size - 1]
            val w1 = s1.sets.maxOf { it.weightKg }
            val w2 = s2.sets.maxOf { it.weightKg }
            val w3 = s3.sets.maxOf { it.weightKg }
            val r1 = s1.sets.sumOf { it.reps }
            val r2 = s2.sets.sumOf { it.reps }
            val r3 = s3.sets.sumOf { it.reps }
            if (w1 == w2 && w2 == w3 && r3 <= r2 && r2 <= r1 && lastAvgR < exercise.maxReps) {
                return CoachRecommendation(
                    targetWeightKg = roundTo2_5(lastMaxW * 0.90),
                    targetReps = exercise.maxReps,
                    targetSets = targetSets,
                    targetRpe = targetRpe,
                    status = CoachStatus.DELOAD,
                    reason = "3-session plateau detected -> -10% reset to rebuild"
                )
            }
        }

        val allHitTop = last.sets.size >= exercise.sets && last.sets.all { it.reps >= exercise.maxReps }
        if (allHitTop && lastAvgRpe <= exercise.targetRpe + 0.5) {
            val nextW = lastMaxW + exercise.stepKg
            return CoachRecommendation(
                targetWeightKg = nextW,
                targetReps = exercise.minReps,
                targetSets = targetSets,
                targetRpe = targetRpe,
                status = CoachStatus.LEVEL_UP,
                reason = "Hit ${exercise.maxReps} reps last session -> AI adds +${exercise.stepKg} kg"
            )
        }

        val nextR = min(exercise.maxReps, lastAvgR.roundToInt() + 1)
        return CoachRecommendation(
            targetWeightKg = lastMaxW,
            targetReps = nextR,
            targetSets = targetSets,
            targetRpe = targetRpe,
            status = CoachStatus.NORMAL,
            reason = "Hold $lastMaxW kg & push for $nextR reps/set"
        )
    }
}
