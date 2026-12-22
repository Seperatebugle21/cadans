import CadansCore
import SwiftUI

/// Asks only what is needed. Which questions follow is decided in the core, from the answers so far.
struct OnboardingFlow: View {
    @Environment(AppModel.self) private var app
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var answers = SwiftNamesKt.emptyAnswers()
    @State private var step = OnboardingStep.welcome
    @State private var existing = false

    private var rules: Onboarding { app.core.onboarding() }

    var body: some View {
        let t = app.t
        NavigationStack {
            Group {
                if existing {
                    Form { AccountContent(signInOnly: true) }.toolbar { backButton(t) }
                } else if step == .welcome {
                    Welcome(onStart: next) { existing = true }
                } else if step == .ready {
                    Ready()
                } else {
                    question.toolbar { backButton(t) }
                }
            }
            .animation(still ? nil : .default, value: step)
        }
    }

    private func backButton(_ t: Texts) -> some ToolbarContent {
        ToolbarItem(placement: .topBarLeading) {
            Button(t[.back], systemImage: "chevron.backward") {
                if existing { existing = false } else if let before = rules.previous(current: step, a: answers) { step = before }
            }
        }
    }

    private func next() {
        guard let target = rules.next(current: step, a: answers) else { return }
        if target == .ready {
            app.introducing = true
            app.core.profiles.finishOnboarding(answers: answers)
        }
        step = target
    }

    private var question: some View {
        Form { questionContent }
            .scrollDismissesKeyboard(.interactively)
            .toolbar {
                ToolbarItem(placement: .principal) {
                    ProgressView(value: rules.progress(current: step)).frame(width: 180).accessibilityHidden(true)
                }
            }
            .navigationBarTitleDisplayMode(.inline)
            .safeAreaInset(edge: .bottom) {
                if step != .tooyoung {
                    Button { next() } label: { Text(app.t[.continue_]).frame(maxWidth: .infinity) }
                        .buttonStyle(.borderedProminent).controlSize(.large).foregroundStyle(Palette.onAccent)
                        .disabled(!rules.canContinue(step: step, a: answers))
                        .padding(.horizontal, 20).padding(.vertical, 12)
                        .frame(maxWidth: pageWidth)
                        .frame(maxWidth: .infinity)
                        .background(.bar)
                }
            }
            .id(step)
    }

    @ViewBuilder
    private var questionContent: some View {
        let t = app.t
        switch step {
        case .birthday: Birthday(answers: $answers)
        case .tooyoung: Intro(title: t[.tooYoungTitle], text: t[.tooYoungBody])
        case .goals:
            Intro(title: t[.goalsTitle], text: t[.goalsBody])
            Section {
                ForEach(rules.goalChoices(a: answers), id: \.self) { goal in
                    let rank = answers.goals.firstIndex(of: goal)
                    Pick(title: t.name(value: goal), on: rank != nil, mark: rank.map { "\($0 + 1)" }) {
                        answers = answers.with(goals: rank == nil ? answers.goals + [goal] : answers.goals.filter { $0 != goal })
                    }
                }
            }
        case .activities:
            Intro(title: t[.activitiesTitle])
            Section {
                ForEach(ActivityType.entries.filter { $0 != .other }, id: \.self) { type in
                    Pick(title: t.name(value: type), on: answers.activities.contains(type)) {
                        answers = answers.with(activities: answers.activities.symmetricDifference([type]))
                    }
                }
            }
        case .experience:
            Intro(title: t[.experienceTitle])
            Section {
                ForEach(Experience.entries, id: \.self) { value in
                    Pick(title: t.name(value: value), on: answers.experience == value) { answers = answers.with(experience: value) }
                }
            }
        case .schedule:
            Intro(title: t[.scheduleTitle])
            Section {
                CountStepper(title: t[.daysPerWeek], value: Int(answers.trainingDays), range: 1...6) { answers = answers.with(trainingDays: $0) }
                CountStepper(title: t[.minutesPerSession], value: Int(answers.sessionMinutes), range: 20...120, step: 10) { answers = answers.with(sessionMinutes: $0) }
            }
        case .equipment:
            let all = Set(Equipment.entries)
            Intro(title: t[.equipmentTitle])
            Section {
                Toggle(t[.fullGym], isOn: Binding { answers.equipment == all } set: { answers = answers.with(equipment: $0 ? all : []) })
            }
            Section {
                ForEach(Equipment.entries, id: \.self) { item in
                    Pick(title: t.name(value: item), on: answers.equipment.contains(item)) {
                        answers = answers.with(equipment: answers.equipment.symmetricDifference([item]))
                    }
                }
            }
        case .body: BodyQuestions(answers: $answers)
        case .import_:
            Intro(title: t[.importTitle], text: t[.importBody])
            Section { AppleHealthButton() }
        case .coach:
            Intro(title: t[.coachTitle], text: t[.coachBody])
            Section {
                ForEach(CoachPermission.entries, id: \.self) { permission in
                    PermissionToggle(permission: permission, on: answers.permissions.contains(permission)) { _ in
                        answers = answers.with(permissions: answers.permissions.symmetricDifference([permission]))
                    }
                }
            }
        default: EmptyView()
        }
    }
}

/// The question itself, above the answers.
private struct Intro: View {
    let title: String
    var text: String?

    var body: some View {
        Section {
            VStack(alignment: .leading, spacing: 10) {
                Text(title).font(.title.weight(.semibold)).fixedSize(horizontal: false, vertical: true).accessibilityAddTraits(.isHeader)
                if let text { Text(text).foregroundStyle(Palette.quiet).fixedSize(horizontal: false, vertical: true) }
            }
            .listRowInsets(EdgeInsets())
            .listRowBackground(Color.clear)
        }
    }
}

private struct Welcome: View {
    @Environment(AppModel.self) private var app
    let onStart: () -> Void
    let onExisting: () -> Void

    var body: some View {
        let t = app.t
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Image("LaunchLogo").padding(.top, 40).accessibilityHidden(true)
                Text(t[.welcomeTitle]).font(.largeTitle.weight(.semibold)).accessibilityAddTraits(.isHeader)
                Text(t[.welcomeBody]).foregroundStyle(Palette.quiet)
                Button(action: onStart) { Text(t[.getStarted]).frame(maxWidth: .infinity) }
                    .buttonStyle(.borderedProminent).foregroundStyle(Palette.onAccent).padding(.top, 16)
                if app.core.account != nil {
                    Button(action: onExisting) { Text(t[.haveAccount]).frame(maxWidth: .infinity) }.buttonStyle(.bordered)
                }
                RestoreButton(title: t[.restoreInstead])
            }
            .controlSize(.large)
            .padding(24)
            .frame(maxWidth: 520)
            .frame(maxWidth: .infinity)
        }
        .background(Palette.paper.ignoresSafeArea())
    }
}

private struct Birthday: View {
    @Environment(AppModel.self) private var app
    @Binding var answers: OnboardingAnswers

    var body: some View {
        let t = app.t
        let today = app.core.today.date
        Intro(title: t[.birthdayTitle], text: t[.birthdayBody])
        Section {
            // Starts far from a likely answer on purpose: an age must be chosen, not accepted.
            DatePicker(t[.dateLabel], selection: Binding { answers.birthDate?.date ?? today } set: { answers = answers.with(birthDate: Day.from($0)) }, in: ...today, displayedComponents: .date)
                .datePickerStyle(.wheel)
                .labelsHidden()
                .frame(maxWidth: .infinity)
            if let birth = answers.birthDate { Text(t.dateLong(day: birth)).font(.headline).frame(maxWidth: .infinity) }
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
        Intro(title: t[.bodyTitle], text: t[.bodyBody])
        Section {
            NumberField(label: t[.height], text: $height, unit: "cm", problem: problem(answers.heightCm?.doubleValue, 100...250))
                .onChange(of: height) { answers = answers.with(heightCm: .some(t.parse(text: height)?.doubleValue)) }
            NumberField(label: t.name(value: Metric.weight), text: $weight, unit: "kg", problem: problem(answers.weightKg?.doubleValue, 30...350))
                .onChange(of: weight) { answers = answers.with(weightKg: .some(t.parse(text: weight)?.doubleValue)) }
        }
        .onAppear {
            height = answers.heightCm.map { t.number(value: $0.doubleValue, decimals: 1) } ?? ""
            weight = answers.weightKg.map { t.number(value: $0.doubleValue, decimals: 1) } ?? ""
        }
        Section(t[.energySexLabel]) {
            ForEach(EnergySex.entries, id: \.self) { value in
                Pick(title: t.name(value: value), on: answers.energySex == value) { answers = answers.with(energySex: value) }
            }
        }
        Section(t[.activityLevelLabel]) {
            ForEach(ActivityLevel.entries, id: \.self) { value in
                Pick(title: t.name(value: value), on: answers.activityLevel == value) { answers = answers.with(activityLevel: value) }
            }
        }
        if answers.energySex != .male {
            Section { Toggle(t[.pregnantLabel], isOn: Binding { answers.pregnantOrNursing } set: { answers = answers.with(pregnantOrNursing: $0) }) }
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
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                Text(t[.readyTitle]).font(.title.weight(.semibold)).accessibilityAddTraits(.isHeader)
                Text(t[plan == nil ? .readyNoPlanBody : .readyPlanBody]).foregroundStyle(Palette.quiet)
                if let plan { PlanPreview(plan: plan).padding(.top, 8) }
            }
            .padding(20)
            .frame(maxWidth: pageWidth, alignment: .leading)
            .frame(maxWidth: .infinity)
        }
        .background(Palette.paper.ignoresSafeArea())
        .safeAreaInset(edge: .bottom) {
            VStack(spacing: 8) {
                Button {
                    if let plan { app.core.training.acceptPlan(plan: plan, replace: false) }
                    app.introducing = false
                } label: { Text(t[plan == nil ? .getStarted : .usePlan]).frame(maxWidth: .infinity) }
                    .buttonStyle(.borderedProminent).foregroundStyle(Palette.onAccent)
                if plan != nil { Button(t[.withoutPlan]) { app.introducing = false }.buttonStyle(.borderless) }
            }
            .controlSize(.large)
            .padding(.horizontal, 20).padding(.vertical, 12)
            .frame(maxWidth: pageWidth)
            .frame(maxWidth: .infinity)
            .background(.bar)
        }
        .onAppear { plan = app.core.starterPlan() }
    }
}

// MARK: Answers

/// A row with a check mark, or with its rank when the order matters.
struct Pick: View {
    let title: String
    let on: Bool
    var mark: String?
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack {
                Text(title).foregroundStyle(Palette.ink)
                Spacer()
                if let mark { Text(mark).font(.headline).foregroundStyle(Palette.accent) }
                Image(systemName: on ? "checkmark.circle.fill" : "circle").font(.title3).foregroundStyle(on ? Palette.accent : Palette.rule).accessibilityHidden(true)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .frame(minHeight: 32)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
    }
}

struct CountStepper: View {
    let title: String
    let value: Int
    let range: ClosedRange<Int>
    var step = 1
    let onChange: (Int) -> Void

    var body: some View {
        Stepper(value: Binding { value } set: { onChange($0) }, in: range, step: step) {
            HStack {
                Text(title)
                Spacer()
                Text("\(value)").font(.headline).monospacedDigit()
            }
        }
        .accessibilityLabel(title)
        .accessibilityValue("\(value)")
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
                Text(app.t.name(value: permission))
                Quiet(app.t.about(value: permission))
            }
        }
    }
}
