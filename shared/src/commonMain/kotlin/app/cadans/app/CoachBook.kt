package app.cadans.app

import app.cadans.coach.Coach
import app.cadans.coach.CoachInput
import app.cadans.coach.CoachMemory
import app.cadans.coach.Insight
import app.cadans.coach.Proposal
import app.cadans.coach.ProposalStatus
import app.cadans.coach.ProposedChange
import app.cadans.model.CoachPermission
import app.cadans.model.Metric
import app.cadans.store.RecordStore
import app.cadans.store.Shelves

class CoachBook internal constructor(
    private val store: RecordStore,
    private val shelves: Shelves,
    private val profiles: ProfileBook,
    private val training: TrainingBook,
    private val nutrition: NutritionBook,
    private val health: HealthBook,
) {
    private val now get() = store.now

    /** Reads only the areas the user switched on. Without a permission the data is not even loaded. */
    fun insights(): List<Insight> {
        val profile = profiles.profile() ?: return emptyList()
        val consents = profiles.consents()
        fun <T> given(permission: CoachPermission, read: () -> T): T? = if (consents.allows(permission)) read() else null

        val today = now.today()
        val input = CoachInput(
            age = profile.ageBandOn(today),
            consents = consents,
            recovery = given(CoachPermission.Recovery) { health.recovery(today) },
            load = given(CoachPermission.Training) { health.load(today, 1).lastOrNull() },
            sleep = given(CoachPermission.Sleep) { health.sleepSummary() },
            sleepGoalMinutes = health.sleepGoalMinutes(),
            intake = given(CoachPermission.Nutrition) { nutrition.lastWeek() },
            target = given(CoachPermission.Nutrition) { profiles.target() },
            restingKcal = given(CoachPermission.Nutrition) { profiles.suggestedTarget()?.restingKcal },
            weightKg = given(CoachPermission.Health) { health.latest(Metric.Weight)?.value },
            weightChangePerWeek = given(CoachPermission.Health) { health.weightChangePerWeek() },
            exercises = given(CoachPermission.Training) { training.progressForCoach() }.orEmpty(),
            musclesBehind = given(CoachPermission.Training) { training.musclesBehind() }.orEmpty(),
            weeksOnTrack = given(CoachPermission.Training) { training.weeksOnTrack() } ?: 0,
            sleepEnergy = given(CoachPermission.Sleep) { given(CoachPermission.Recovery) { health.sleepAndEnergy() } },
            sleepTraining = given(CoachPermission.Sleep) { given(CoachPermission.Training) { health.sleepAndTraining() } },
        )
        val declined = recentlyDeclined()
        return Coach.insights(input).map { if (it.kind.name in declined) it.copy(proposal = null) else it }
    }

    /** A declined suggestion stays away for four weeks. */
    private fun recentlyDeclined(): Set<String> =
        store.all(shelves.proposals).filter { it.status == ProposalStatus.Declined && (it.decidedAtMs ?: 0) > now.ms() - 28 * DAY_MS }.map { it.kind }.toSet()

    fun decisions(): List<Proposal> = store.all(shelves.proposals).sortedByDescending { it.createdAtMs }

    /** Applies the change, but only if what it was based on is still the same. */
    fun approve(insight: Insight): Boolean {
        val change = insight.proposal ?: return false
        val applied = when (change) {
            is ProposedChange.NewTarget -> if (profiles.target() == change.before) {
                store.save(shelves.target, change.after)
                true
            } else {
                false
            }
            is ProposedChange.NewRoutine -> if (training.routine(change.before.id) == change.before) {
                training.saveRoutine(change.after)
                true
            } else {
                false
            }
        }
        if (applied) decide(insight, change, ProposalStatus.Approved)
        return applied
    }

    fun decline(insight: Insight) {
        insight.proposal?.let { decide(insight, it, ProposalStatus.Declined) }
    }

    private fun decide(insight: Insight, change: ProposedChange, status: ProposalStatus) =
        store.save(shelves.proposals, Proposal(store.newId(), insight.kind.name, change, now.ms(), status, now.ms()))

    fun memories(): List<CoachMemory> = store.all(shelves.memories).sortedByDescending { it.createdAtMs }

    fun remember(text: String): CoachMemory? {
        if (text.isBlank() || !profiles.allows(CoachPermission.Memory)) return null
        return CoachMemory(store.newId(), text.trim(), now.ms(), byUser = true).also { store.save(shelves.memories, it) }
    }

    fun editMemory(memory: CoachMemory) = store.save(shelves.memories, memory)

    fun forget(id: String) = store.delete(shelves.memories, id)

    fun forgetEverything() {
        memories().forEach { store.delete(shelves.memories, it.id) }
        decisions().forEach { store.delete(shelves.proposals, it.id) }
    }

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
