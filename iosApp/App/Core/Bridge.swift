import CadansCore
import Foundation

typealias Day = Kotlinx_datetimeLocalDate

// Small additions that make the Kotlin core read like Swift. Nothing here decides anything.

extension Texts {
    subscript(_ key: T) -> String { self.get(key: key) }
}

extension AppCore {
    var today: Day { store.now.today() }
    var nowMs: Int64 { store.now.ms() }
}

extension ChallengeDraft {
    func with(
        measure: Measure? = nil, mode: ChallengeMode? = nil, target: Int? = nil, period: Period? = nil, periods: Int? = nil, starts: Day? = nil, people: Set<String>? = nil,
        what: String? = nil, title: String? = nil, restDays: Set<Int>? = nil, misses: Int?? = nil, breaks: BreakRule? = nil, proof: ProofRule? = nil, confirmations: Int? = nil,
        teams: [String]? = nil, repeats: Bool? = nil, group: String? = nil, growth: Growth?? = nil
    ) -> ChallengeDraft {
        doCopy(
            measure: measure ?? self.measure, mode: mode ?? self.mode, target: target.map(Int32.init) ?? self.target,
            period: period ?? self.period, periods: periods.map(Int32.init) ?? self.periods, starts: starts ?? self.starts, people: people ?? self.people,
            what: what ?? self.what, title: title ?? self.title, restDays: restDays.map { Set($0.map(\.boxed)) } ?? self.restDays, misses: misses.map { $0?.boxed } ?? self.misses,
            breaks: breaks ?? self.breaks, proof: proof ?? self.proof, confirmations: confirmations.map(Int32.init) ?? self.confirmations,
            teams: teams ?? self.teams, repeats: repeats ?? self.repeats, group: group ?? self.group, growth: growth ?? self.growth
        )
    }
}

extension Growth {
    func with(step: Int? = nil, every: Int? = nil, top: Int?? = nil) -> Growth {
        doCopy(step: step.map(Int32.init) ?? self.step, every: every.map(Int32.init) ?? self.every, top: top.map { $0?.boxed } ?? self.top)
    }
}

extension Day {
    func shifted(_ days: Int) -> Day { Days.shared.shift(day: self, days: Int32(days)) }
    var iso: String { Days.shared.iso(day: self) }
    func isAfter(_ other: Day) -> Bool { toEpochDays() > other.toEpochDays() }

    /// Noon, so that no change of the clock can move it to another day.
    var date: Date {
        Calendar.gregorian.date(from: DateComponents(year: Int(year), month: Int(Days.shared.month(day: self)), day: Int(day), hour: 12)) ?? .now
    }

    static func from(_ date: Date) -> Day {
        let parts = Calendar.gregorian.dateComponents([.year, .month, .day], from: date)
        return Days.shared.of(year: Int32(parts.year!), month: Int32(parts.month!), day: Int32(parts.day!))
    }
}

extension Calendar {
    static var gregorian: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .current
        return calendar
    }
}

extension Date {
    var ms: Int64 { Int64((timeIntervalSince1970 * 1000).rounded()) }
    init(ms: Int64) { self.init(timeIntervalSince1970: Double(ms) / 1000) }

    /// Minutes since midnight on the clock of this device.
    var minuteOfDay: Int {
        let parts = Calendar.gregorian.dateComponents([.hour, .minute], from: self)
        return parts.hour! * 60 + parts.minute!
    }

    static func at(minuteOfDay: Int, on day: Date = .now) -> Date {
        Calendar.gregorian.date(bySettingHour: minuteOfDay / 60, minute: minuteOfDay % 60, second: 0, of: day) ?? day
    }
}

extension Double { var boxed: KotlinDouble { KotlinDouble(value: self) } }
extension Int { var boxed: KotlinInt { KotlinInt(value: Int32(self)) } }

extension Nutrients {
    subscript(_ nutrient: Nutrient) -> Double? { self.get(nutrient: nutrient)?.doubleValue }
}

extension DayNutrition {
    func amount(_ nutrient: Nutrient) -> Double { totals[nutrient]?.amount ?? 0 }
}

extension String {
    var trimmed: String { trimmingCharacters(in: .whitespacesAndNewlines) }
    var nonEmpty: String? { isEmpty ? nil : self }
}

// Kotlin's copy() has no default arguments in Swift. A double optional tells "leave it" (nil) from "make it empty" (.some(nil)).

extension SetEntry {
    func with(kind: SetKind? = nil, weightKg: Double?? = nil, reps: Int?? = nil, seconds: Int?? = nil, rir: Int?? = nil, done: Bool? = nil) -> SetEntry {
        doCopy(
            id: id, kind: kind ?? self.kind, weightKg: weightKg.map { $0?.boxed } ?? self.weightKg, reps: reps.map { $0?.boxed } ?? self.reps,
            seconds: seconds.map { $0?.boxed } ?? self.seconds, metres: metres, rpe: rpe, rir: rir.map { $0?.boxed } ?? self.rir, done: done ?? self.done
        )
    }
}

extension WorkoutExercise {
    func with(sets: [SetEntry]) -> WorkoutExercise {
        doCopy(id: id, exerciseId: exerciseId, name: name, group: group, restSeconds: restSeconds, note: note, sets: sets, timed: timed)
    }
}

extension Workout {
    func with(exercises: [WorkoutExercise]? = nil, note: String? = nil) -> Workout {
        doCopy(
            id: id, name: name, startedAtMs: startedAtMs, endedAtMs: endedAtMs, routineId: routineId,
            exercises: exercises ?? self.exercises, effort: effort, note: note ?? self.note,
            energyKcal: energyKcal, energyEstimated: energyEstimated, averageHeartRate: averageHeartRate, byHand: byHand, muscles: muscles
        )
    }
}

extension RoutineExercise {
    func with(sets: Int? = nil, reps: RepRange? = nil, restSeconds: Int? = nil) -> RoutineExercise {
        doCopy(
            id: id, exerciseId: exerciseId, name: name, sets: sets.map(Int32.init) ?? self.sets, reps: reps ?? self.reps,
            restSeconds: restSeconds.map(Int32.init) ?? self.restSeconds, group: group, timed: timed, kg: kg
        )
    }
}

extension Routine {
    func with(name: String? = nil, exercises: [RoutineExercise]? = nil) -> Routine {
        doCopy(id: id, name: name ?? self.name, plan: plan, order: order, exercises: exercises ?? self.exercises, schedule: schedule)
    }

    func with(schedule: Schedule?) -> Routine { doCopy(id: id, name: name, plan: plan, order: order, exercises: exercises, schedule: schedule) }
}

extension Schedule {
    func with(from: Day? = nil, everyDays: Int? = nil) -> Schedule {
        doCopy(from: from ?? self.from, weekdays: weekdays, everyDays: everyDays?.boxed ?? self.everyDays)
    }
}

extension PlanWish {
    func with(focus: Set<MuscleFocus>? = nil, intensity: PlanIntensity? = nil, minutes: Int? = nil, days: Int? = nil, equipment: Set<Equipment>? = nil) -> PlanWish {
        doCopy(
            focus: focus ?? self.focus, intensity: intensity ?? self.intensity, minutes: minutes.map(Int32.init) ?? self.minutes,
            days: days.map(Int32.init) ?? self.days, equipment: equipment ?? self.equipment
        )
    }
}

extension FoodLog {
    func with(grams: Double) -> FoodLog { doCopy(id: id, day: day, meal: meal, food: food, grams: grams, loggedAtMs: loggedAtMs, planned: planned) }
}

extension NutritionTarget {
    func manual(energy: Int?, protein: Int?, carbs: Int?, fat: Int?) -> NutritionTarget {
        doCopy(
            aim: aim, energyKcal: energy?.boxed, proteinG: protein?.boxed, carbsG: carbs?.boxed, fatG: fat?.boxed,
            fiberG: fiberG, waterMl: waterMl, manual: true
        )
    }
}

extension CoachMemory {
    func with(text: String) -> CoachMemory { doCopy(id: id, text: text, createdAtMs: createdAtMs, byUser: byUser) }
}

extension Profile {
    func with(
        displayName: String? = nil, energySex: EnergySex? = nil, heightCm: Double?? = nil, goals: [Goal]? = nil, experience: Experience? = nil,
        activityLevel: ActivityLevel? = nil, activities: [ActivityType]? = nil, trainingDays: Int? = nil, sessionMinutes: Int? = nil,
        equipment: Set<Equipment>? = nil, pregnantOrNursing: Bool? = nil
    ) -> Profile {
        doCopy(
            birthDate: birthDate, displayName: displayName ?? self.displayName, energySex: energySex ?? self.energySex,
            heightCm: heightCm.map { $0?.boxed } ?? self.heightCm, goals: goals ?? self.goals, experience: experience ?? self.experience,
            activityLevel: activityLevel ?? self.activityLevel, activities: activities ?? self.activities,
            trainingDaysPerWeek: trainingDays.map(Int32.init) ?? trainingDaysPerWeek, sessionMinutes: sessionMinutes.map(Int32.init) ?? self.sessionMinutes,
            equipment: equipment ?? self.equipment, pregnantOrNursing: pregnantOrNursing ?? self.pregnantOrNursing
        )
    }
}

extension OnboardingAnswers {
    func with(
        birthDate: Day? = nil, goals: [GoalType]? = nil, activities: Set<ActivityType>? = nil, experience: Experience? = nil,
        trainingDays: Int? = nil, sessionMinutes: Int? = nil, equipment: Set<Equipment>? = nil, heightCm: Double?? = nil, weightKg: Double?? = nil,
        energySex: EnergySex? = nil, activityLevel: ActivityLevel? = nil, pregnantOrNursing: Bool? = nil, permissions: Set<CoachPermission>? = nil
    ) -> OnboardingAnswers {
        doCopy(
            birthDate: birthDate ?? self.birthDate, goals: goals ?? self.goals, activities: activities ?? self.activities,
            experience: experience ?? self.experience, trainingDays: trainingDays.map(Int32.init) ?? self.trainingDays,
            sessionMinutes: sessionMinutes.map(Int32.init) ?? self.sessionMinutes, equipment: equipment ?? self.equipment,
            heightCm: heightCm.map { $0?.boxed } ?? self.heightCm, weightKg: weightKg.map { $0?.boxed } ?? self.weightKg,
            energySex: energySex ?? self.energySex, activityLevel: activityLevel ?? self.activityLevel,
            pregnantOrNursing: pregnantOrNursing ?? self.pregnantOrNursing, permissions: permissions ?? self.permissions
        )
    }
}
