import CadansCore
import Foundation

extension Snapshot {
    /// Null while there is no profile, so the widgets then invite to open the app.
    static func make(_ core: AppCore) throws -> Snapshot? {
        guard core.profiles.profile() != nil else { return nil }
        let t = core.texts()
        let today = core.today
        let food = try core.nutrition.summary(day: today)
        let target = try core.profiles.target()
        let goal = target.energyKcal?.doubleValue
        let energy = food.amount(.energy)

        func protein(_ grams: Double) -> String {
            let aim = target.proteinG.map { " / \($0)" } ?? ""
            return "\(t.name(value: Nutrient.protein)) \(t.number(value: grams, decimals: 0))\(aim) g"
        }
        let active = core.training.activeWorkout()
        let week = try core.weekRhythm()
        let spoken = week.filter { $0.value > 0 }.map { "\(t.weekday(day: $0.day)) \(t.duration(minutes: Int32($0.value)))" }.joined(separator: ", ")
        let next = try active?.name ?? core.training.nextRoutine()?.name ?? t[.noRoutinesTitle]
        return try Snapshot(
            day: today.date,
            food: Food(
                title: t[.widgetFoodTitle], energy: Int(energy.rounded()), goal: goal.map { Int($0) },
                energyText: t.number(value: energy, decimals: 0), goalText: goal.map { "/ \(t.kcal(value: $0))" } ?? "kcal", proteinText: protein(food.amount(.protein)),
                freshEnergyText: "0", freshProteinText: protein(0)
            ),
            training: Training(
                title: t[active == nil ? .widgetTrainingTitle : .resumeWorkout],
                name: next,
                weekStart: week.first?.day.date ?? today.date, minutes: week.map(\.value), letters: t.weekdayLetters(),
                spoken: spoken.nonEmpty ?? t[.nothingLoggedYet]
            ),
            days: core.glances().map { glance in
                Glance(day: glance.day.date, title: glance.title, lines: glance.lines.map { Glance.Line(symbol: symbol($0.kind), text: $0.text) }, next: glance.next)
            }
        )
    }

    private static func symbol(_ kind: GlanceKind) -> String {
        switch kind {
        case .training: "dumbbell.fill"
        case .challenge: "trophy.fill"
        case .done: "checkmark"
        case .rest: "bed.double.fill"
        default: "sun.max.fill"
        }
    }
}
