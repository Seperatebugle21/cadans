package app.cadans.app

import app.cadans.home.HomeCard
import app.cadans.home.HomeLayout
import app.cadans.model.ActivityType
import app.cadans.model.CoachPermission
import app.cadans.model.ConsentLog
import app.cadans.model.EnergyAim
import app.cadans.model.Measurement
import app.cadans.model.Metric
import app.cadans.model.NutritionTarget
import app.cadans.model.Profile
import app.cadans.nutrition.TargetProposal
import app.cadans.nutrition.Targets
import app.cadans.onboarding.Onboarding
import app.cadans.onboarding.OnboardingAnswers
import app.cadans.store.RecordStore
import app.cadans.store.Shelves

class ProfileBook internal constructor(private val store: RecordStore, private val shelves: Shelves) {
    fun profile(): Profile? = store.get(shelves.profile, Shelves.ONLY)

    fun save(profile: Profile) {
        store.save(shelves.profile, profile)
        recalculate()
    }

    fun finishOnboarding(answers: OnboardingAnswers) {
        val profile = Onboarding(store.now.today()).profile(answers)
        answers.weightKg?.let {
            store.save(shelves.measurements, Measurement(store.newId(), Metric.Weight, it, store.now.today(), store.now.ms()))
        }
        CoachPermission.entries.forEach { setPermission(it, it in answers.permissions) }
        save(profile)
    }

    fun consents(): ConsentLog = store.get(shelves.consents, Shelves.ONLY) ?: ConsentLog()

    fun allows(permission: CoachPermission): Boolean = consents().allows(permission)

    fun setPermission(permission: CoachPermission, granted: Boolean) {
        val before = consents()
        val after = before.record(permission, granted, store.now.ms())
        if (after != before) store.save(shelves.consents, after)
    }

    /** Every permission in one go, each with its own line in the log. */
    fun setPermissions(granted: Boolean) {
        val before = consents()
        val after = CoachPermission.entries.fold(before) { log, permission -> log.record(permission, granted, store.now.ms()) }
        if (after != before) store.save(shelves.consents, after)
    }

    /** Somebody under 18 gets no energy figures. */
    internal fun hidesEnergy(): Boolean = profile()?.ageBandOn(store.now.today())?.isMinor ?: true

    /** What [minutes] of [type] burn above resting, with the MET formula. Null without a weight, and for somebody under 18. */
    internal fun energyOf(type: ActivityType, minutes: Int): Double? =
        if (hidesEnergy()) null else latestWeight()?.let { (type.met - 1) * it * minutes / 60.0 }

    @Throws(Exception::class)
    fun target(): NutritionTarget = store.get(shelves.target, Shelves.ONLY) ?: NutritionTarget(EnergyAim.Maintain)

    /** What the app would calculate now, with the reasons. Does not change anything. */
    @Throws(Exception::class)
    fun suggestedTarget(): TargetProposal? = profile()?.let { Targets.propose(it, latestWeight(), store.now.today()) }

    /**
     * Returns the reason when the numbers are refused, or null when they were saved. With [insist] somebody read why
     * it is not advised and chose it anyway. That only helps for a problem that says so.
     */
    fun setManualTarget(target: NutritionTarget, insist: Boolean): Targets.ManualProblem? {
        val profile = profile() ?: return null
        target.energyKcal?.let { energy ->
            Targets.check(energy, profile, latestWeight(), store.now.today())?.let { if (!insist || !it.mayInsist) return it }
        }
        store.save(shelves.target, target.copy(manual = true))
        return null
    }

    /** What is not advised about the target of now, for somebody who chose it anyway. */
    @Throws(Exception::class)
    fun targetWarning(): Targets.ManualProblem? =
        profile()?.let { profile -> target().energyKcal?.let { Targets.check(it, profile, latestWeight(), store.now.today()) } }

    @Throws(Exception::class)
    fun lowestAdvised(): Int? = profile()?.let { Targets.lowestAdvised(it, latestWeight(), store.now.today()) }

    fun useSuggestedTarget() {
        suggestedTarget()?.let { store.save(shelves.target, it.target.copy(waterMl = target().waterMl)) }
    }

    fun setWaterGoal(millilitres: Int) = store.save(shelves.target, target().copy(waterMl = millilitres.coerceIn(500, 6000)))

    /** Keeps numbers that the user typed; only replaces calculated ones. */
    internal fun recalculate() {
        val current = store.get(shelves.target, Shelves.ONLY)
        val next = suggestedTarget()?.target ?: return
        val minor = profile()?.ageBandOn(store.now.today())?.isMinor ?: false
        if (current?.manual == true && !minor) return
        val merged = next.copy(waterMl = current?.waterMl ?: next.waterMl)
        if (merged != current) store.save(shelves.target, merged)
    }

    fun latestWeight(): Double? = store.newest(shelves.measurements, "metric", Metric.Weight.name).reduceOrNull { a, b -> if (b.atMs >= a.atMs) b else a }?.value

    fun homeLayout(): HomeLayout = store.get(shelves.home, Shelves.ONLY) ?: HomeLayout()

    fun saveHomeLayout(order: List<HomeCard>, hidden: Set<HomeCard>) = store.save(shelves.home, HomeLayout(order, hidden))

    fun resetHomeLayout() = store.save(shelves.home, HomeLayout())
}
