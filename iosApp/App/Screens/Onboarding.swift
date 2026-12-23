import CadansCore
import SwiftUI

private extension OnboardingStep {
    /// Each step has its own colour, which floods the screen from below.
    var hue: Hue {
        switch self {
        case .birthday, .tooyoung: .blush
        case .goals, .body: .food
        case .activities: .friends
        case .experience, .import: .sky
        case .schedule: .health
        case .coach: .night
        default: .training
        }
    }
}

/// Asks only what is needed. Which questions follow is decided in the core, from the answers so far.
struct OnboardingFlow: View {
    @Environment(AppModel.self) private var app
    @Environment(\.evening) private var evening
    @State private var answers = SwiftNamesKt.emptyAnswers()
    @State private var step = OnboardingStep.welcome
    @State private var existing = false
    @State private var curtain = Curtain()
    @State private var arrival = Arrival()
    @State private var size = CGSize.zero

    private var rules: Onboarding { app.core.onboarding() }
    private var hue: Hue { existing ? .home : step.hue }

    var body: some View {
        let t = app.t
        let ground = hue.ground(evening: evening)
        NavigationStack {
            Group {
                if existing {
                    Fields { AccountContent(signInOnly: true) }
                } else if step == .welcome {
                    Welcome(onStart: next) { move(.home, back: false) { existing = true } }
                } else if step == .ready {
                    Ready()
                } else {
                    Question(step: step, answers: $answers, rules: rules, onNext: next).id(step)
                }
            }
            .background(ground.field.ignoresSafeArea())
            .navigationTitle("")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                if existing || (step != .welcome && step != .ready) {
                    ToolbarItem(placement: .topBarLeading) { Button(t[.back], systemImage: "chevron.backward", action: back) }
                }
                if !existing, step != .welcome, step != .ready {
                    ToolbarItem(placement: .principal) { Progress(share: rules.progress(current: step)) }
                }
            }
            .bar(ground)
        }
        .painted(hue)
        .environment(\.arrival, arrival)
        .onGeometryChange(for: CGSize.self) { $0.size } action: { size = $0 }
        .overlay { CurtainView(curtain: curtain) }
    }

    private func back() {
        if existing { return move(OnboardingStep.welcome.hue, back: true) { existing = false } }
        guard let before = rules.previous(current: step, a: answers) else { return }
        move(before.hue, back: true) { step = before }
    }

    private func next() {
        guard let target = rules.next(current: step, a: answers) else { return }
        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
        move(target.hue, back: false) {
            if target == .ready {
                app.introducing = true
                app.core.profiles.finishOnboarding(answers: answers)
                Feel.done()
            }
            step = target
        }
    }

    /// Going on pours in from the button at the bottom, going back from the button at the top.
    private func move(_ hue: Hue, back: Bool, _ change: @escaping () -> Void) {
        let from = back ? CGRect(x: 20, y: 60, width: 44, height: 44) : CGRect(x: size.width / 2 - 30, y: size.height - 60, width: 60, height: 60)
        curtain.draw(from: from, hue.ground(evening: evening).field) {
            arrival.again()
            change()
        }
    }
}

private struct Progress: View {
    @Environment(\.ground) private var ground
    @Environment(\.accessibilityReduceMotion) private var still
    let share: Double
    @State private var shown = 0.0

    var body: some View {
        Capsule().fill(ground.panel).frame(width: 200, height: 10)
            .overlay(alignment: .leading) { Capsule().fill(ground.mark).frame(width: max(200 * shown, 10)) }
            .onAppear { shown = share }
            .onChange(of: share) { withAnimation(still ? nil : .settle) { shown = share } }
            .accessibilityHidden(true)
    }
}

/// A page of the questions: what scrolls, and what stays at the bottom.
private struct Sheet<Content: View, Bottom: View>: View {
    @Environment(\.ground) private var ground
    @ViewBuilder let content: Content
    @ViewBuilder let bottom: Bottom

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 8) { InTurn { content } }
                .padding(.horizontal, pageEdge).padding(.vertical, 12)
                .frame(maxWidth: pageWidth, alignment: .leading)
                .frame(maxWidth: .infinity)
        }
        .scrollDismissesKeyboard(.interactively)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            VStack(spacing: 8) { bottom }
                .padding(.horizontal, pageEdge).padding(.vertical, 12)
                .frame(maxWidth: pageWidth)
                .frame(maxWidth: .infinity)
                .background(ground.field)
        }
    }
}

private struct Question: View {
    @Environment(AppModel.self) private var app
    let step: OnboardingStep
    @Binding var answers: OnboardingAnswers
    let rules: Onboarding
    let onNext: () -> Void

    var body: some View {
        Sheet { content } bottom: {
            if step != .tooyoung { Go(app.t[.continue_], action: onNext).disabled(!rules.canContinue(step: step, a: answers)) }
        }
    }

    @ViewBuilder
    private var content: some View {
        let t = app.t
        switch step {
        case .birthday: Birthday(answers: $answers)
        case .tooyoung: Intro(title: t[.tooYoungTitle], text: t[.tooYoungBody])
        case .goals:
            Intro(title: t[.goalsTitle], text: t[.goalsBody])
            ForEach(rules.goalChoices(a: answers), id: \.self) { goal in
                let rank = answers.goals.firstIndex(of: goal)
                Pick(title: t.name(value: goal), on: rank != nil, mark: rank.map { "\($0 + 1)" }) {
                    answers = answers.with(goals: rank == nil ? answers.goals + [goal] : answers.goals.filter { $0 != goal })
                }
            }
        case .activities:
            Intro(title: t[.activitiesTitle])
            Choices(items: ActivityType.entries.filter { $0 != .other }, isOn: { answers.activities.contains($0) }, name: { t.name(value: $0) }) { type in
                answers = answers.with(activities: answers.activities.symmetricDifference([type]))
            }
        case .experience:
            Intro(title: t[.experienceTitle])
            ForEach(Experience.entries, id: \.self) { value in
                Pick(title: t.name(value: value), on: answers.experience == value) { answers = answers.with(experience: value) }
            }
        case .schedule:
            Intro(title: t[.scheduleTitle])
            Dial(title: t[.daysPerWeek], value: Int(answers.trainingDays), range: 1...6) { answers = answers.with(trainingDays: $0) }
            Dial(title: t[.minutesPerSession], value: Int(answers.sessionMinutes), range: 20...120, step: 10) { answers = answers.with(sessionMinutes: $0) }
        case .equipment:
            let all = Set(Equipment.entries)
            Intro(title: t[.equipmentTitle])
            Toggle(isOn: Binding { answers.equipment == all } set: { answers = answers.with(equipment: $0 ? all : []) }) { Text(t[.fullGym]).look(.name) }.padding(.vertical, 10)
            ForEach(Equipment.entries, id: \.self) { item in
                Pick(title: t.name(value: item), on: answers.equipment.contains(item)) {
                    answers = answers.with(equipment: answers.equipment.symmetricDifference([item]))
                }
            }
        case .body: BodyQuestions(answers: $answers)
        case .import:
            Intro(title: t[.importTitle], text: t[.importBody])
            AppleHealthButton()
        case .coach:
            let every = Set(CoachPermission.entries)
            Intro(title: t[.coachTitle], text: t[.coachBody])
            Button(t[answers.permissions == every ? .allOff : .allOn]) {
                Feel.tap()
                withAnimation(.settle) { answers = answers.with(permissions: answers.permissions == every ? [] : every) }
            }
            .soft().padding(.bottom, 8)
            ForEach(CoachPermission.entries, id: \.self) { permission in
                PermissionToggle(permission: permission, on: answers.permissions.contains(permission)) { _ in
                    answers = answers.with(permissions: answers.permissions.symmetricDifference([permission]))
                }
            }
        default: EmptyView()
        }
    }
}

/// The question itself, above the answers.
private struct Intro: View {
    @Environment(\.ground) private var ground
    let title: String
    var text: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Headline(title, .lead)
            if let text { Text(text).foregroundStyle(ground.quiet).fixedSize(horizontal: false, vertical: true) }
        }
        .padding(.bottom, 16)
    }
}

/// A number that takes a third of the screen, with its two buttons beside it.
private struct Dial: View {
    @Environment(AppModel.self) private var app
    let title: String
    let value: Int
    let range: ClosedRange<Int>
    var step = 1
    let onChange: (Int) -> Void

    var body: some View {
        HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 0) {
                Rolling("\(value)", .giant)
                Text(title).look(.name)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            Round(symbol: "minus", strong: false) { change(-step) }.disabled(value <= range.lowerBound)
            Round(symbol: "plus", strong: true) { change(step) }.disabled(value >= range.upperBound)
        }
        .padding(.vertical, 14)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(title)
        .accessibilityValue("\(value)")
        .accessibilityAdjustableAction { change($0 == .increment ? step : -step) }
    }

    private func change(_ by: Int) {
        let new = min(max(value + by, range.lowerBound), range.upperBound)
        guard new != value else { return }
        Feel.tick()
        onChange(new)
    }

    private struct Round: View {
        @Environment(\.ground) private var ground
        @Environment(\.isEnabled) private var on
        let symbol: String
        let strong: Bool
        let action: () -> Void

        var body: some View {
            Button(action: action) {
                Image(systemName: symbol).font(.system(size: 24, weight: .heavy))
                    .foregroundStyle(!on ? ground.outline : strong ? ground.onAction : ground.ink)
                    .frame(width: 64, height: 64)
                    .background(strong && on ? ground.action : ground.panel, in: Circle())
                    .contentShape(Circle())
            }
            .pressable()
        }
    }
}

private struct Welcome: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let onStart: () -> Void
    let onExisting: () -> Void

    var body: some View {
        let t = app.t
        Sheet {
            Beat().frame(height: 232).padding(.vertical, 12)
            Headline(t[.welcomeTitle], .lead)
            Text(t[.welcomeBody]).foregroundStyle(ground.quiet).padding(.top, 8)
        } bottom: {
            Go(t[.getStarted], action: onStart)
            if app.core.account != nil {
                Button(action: onExisting) { Text(t[.haveAccount]).frame(maxWidth: .infinity) }.soft()
            }
            RestoreButton(title: t[.restoreInstead]).flush()
        }
    }
}

/// The strokes of the logo as large as the screen, moving like somebody at work.
private struct Beat: View {
    @Environment(\.ground) private var ground

    var body: some View {
        let (mark, pop) = (ground.mark, ground.pop)
        Alive(drifts: 2.6) { context, size, grown, _, drift in
            let step = size.width / 4
            for (index, share) in [0.36, 0.67, 1, 0.5].enumerated() {
                // One after the other, not all at once.
                let own = min(max(grown * 1.6 - CGFloat(index) * 0.2, 0), 1)
                let wave = 0.9 + 0.1 * sin((drift + CGFloat(index) * 0.16) * 2 * .pi)
                let tall = max(size.height * share * wave * own, 0)
                let stroke = CGRect(x: CGFloat(index) * step + step * 0.13, y: (size.height - tall) / 2, width: step * 0.74, height: tall)
                context.fill(Path(roundedRect: stroke, cornerRadius: min(step * 0.37, tall / 2)), with: .color(index == 2 ? pop : mark))
            }
        }
    }
}

private struct Birthday: View {
    @Environment(AppModel.self) private var app
    @Binding var answers: OnboardingAnswers

    var body: some View {
        let t = app.t
        let today = app.core.today.date
        Intro(title: t[.birthdayTitle], text: t[.birthdayBody])
        Panel {
            Text(answers.birthDate.map { t.dateLong(day: $0) } ?? t[.dateLabel]).look(.subhead)
                .contentTransition(.numericText()).animation(.settle, value: answers.birthDate?.iso)
            // Starts far from a likely answer on purpose: an age must be chosen, not accepted.
            DatePicker(t[.dateLabel], selection: Binding { answers.birthDate?.date ?? today } set: { answers = answers.with(birthDate: Day.from($0)) }, in: ...today, displayedComponents: .date)
                .datePickerStyle(.wheel)
                .labelsHidden()
                .frame(maxWidth: .infinity)
        }
    }
}

private struct BodyQuestions: View {
    @Environment(AppModel.self) private var app
    @Binding var answers: OnboardingAnswers
    @State private var height = ""
    @State private var weight = ""

    var body: some View {
        let t = app.t
        let tall = problem(answers.heightCm?.doubleValue, 100...250)
        let heavy = problem(answers.weightKg?.doubleValue, 30...350)
        Intro(title: t[.bodyTitle], text: t[.bodyBody])
        NumberField(label: t[.height], text: $height, unit: "cm", problem: tall).framed(wrong: tall != nil)
            .onChange(of: height) { answers = answers.with(heightCm: .some(t.parse(text: height)?.doubleValue)) }
            .onAppear { height = answers.heightCm.map { t.number(value: $0.doubleValue, decimals: 1) } ?? "" }
        NumberField(label: t.name(value: Metric.weight), text: $weight, unit: "kg", problem: heavy).framed(wrong: heavy != nil)
            .onChange(of: weight) { answers = answers.with(weightKg: .some(t.parse(text: weight)?.doubleValue)) }
            .onAppear { weight = answers.weightKg.map { t.number(value: $0.doubleValue, decimals: 1) } ?? "" }
        Heading(title: t[.energySexLabel])
        Choices(items: EnergySex.entries, isOn: { answers.energySex == $0 }, name: { t.name(value: $0) }) { answers = answers.with(energySex: $0) }
        Heading(title: t[.activityLevelLabel])
        ForEach(ActivityLevel.entries, id: \.self) { value in
            Pick(title: t.name(value: value), on: answers.activityLevel == value) { answers = answers.with(activityLevel: value) }
        }
        if answers.energySex != .male {
            Toggle(isOn: Binding { answers.pregnantOrNursing } set: { answers = answers.with(pregnantOrNursing: $0) }) { Text(t[.pregnantLabel]).look(.name) }.padding(.vertical, 10)
        }
    }

    private func problem(_ value: Double?, _ range: ClosedRange<Double>) -> String? {
        value.map(range.contains) == false ? app.t[.checkNumber] : nil
    }
}

private struct Ready: View {
    @Environment(AppModel.self) private var app
    @State private var plan: TrainingPlan?

    var body: some View {
        let t = app.t
        Sheet {
            Intro(title: t[.readyTitle], text: t[plan == nil ? .readyNoPlanBody : .readyPlanBody])
            if let plan { VStack(spacing: 0) { PlanPreview(plan: plan) } }
        } bottom: {
            Go(t[plan == nil ? .getStarted : .usePlan]) {
                if let plan { app.core.training.acceptPlan(plan: plan, replace: false) }
                app.introducing = false
            }
            if plan != nil { Button(t[.withoutPlan]) { app.introducing = false }.flush() }
        }
        .onAppear { plan = app.core.starterPlan() }
    }
}

struct PermissionToggle: View {
    @Environment(AppModel.self) private var app
    let permission: CoachPermission
    let on: Bool
    let set: (Bool) -> Void

    var body: some View {
        Toggle(isOn: Binding { on } set: { set($0) }) {
            VStack(alignment: .leading, spacing: 2) {
                Text(app.t.name(value: permission)).look(.name)
                Quiet(app.t.about(value: permission))
            }
        }
        .padding(.vertical, 6)
    }
}
