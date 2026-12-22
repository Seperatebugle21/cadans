import CadansCore
import SwiftUI

/// The name, where it stands and a bar. Also used on the first screen.
struct MilestoneBlock: View {
    @Environment(AppModel.self) private var app
    let progress: MilestoneProgress
    var color = Palette.move
    var quiet = Palette.quiet

    var body: some View {
        let t = app.t
        let status = t.status(progress: progress)
        let now = progress.now.map { t.value(milestone: progress.milestone, amount: $0.doubleValue) }
        VStack(alignment: .leading, spacing: 6) {
            Text(t.title(milestone: progress.milestone)).font(.headline)
            Meter(value: progress.share, goal: 1, color: color, label: "")
            Text([now, status].compactMap { $0 }.joined(separator: " · ")).font(.subheadline).foregroundStyle(quiet).fixedSize(horizontal: false, vertical: true)
        }
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }
}

struct MilestonesScreen: View {
    @Environment(AppModel.self) private var app
    @State private var list: [MilestoneProgress]?
    @State private var adding = false
    @State private var deleting: Milestone?

    var body: some View {
        let t = app.t
        let name = deleting.map { t.title(milestone: $0) } ?? ""
        Page(title: t.name(value: HomeCard.milestones)) {
            if let list {
                if list.isEmpty { EmptyNote(text: t[.milestonesEmpty], action: t[.milestoneNew]) { adding = true } } else {
                    Quiet(t[.milestonesNote]).padding(.vertical, 8).listRowSeparator(.hidden)
                }
                ForEach(list, id: \.milestone.id) { progress in
                    HStack(spacing: 0) {
                        MilestoneBlock(progress: progress)
                        IconButton(symbol: "trash", label: "\(t[.delete_]): \(t.title(milestone: progress.milestone))", tint: Palette.quiet) { deleting = progress.milestone }
                    }
                }
            }
        }
        .toolbar { Button(t[.milestoneNew], systemImage: "plus") { adding = true } }
        .reads($list) { $0.milestones.all() }
        .sheet(isPresented: $adding) { MilestoneSheet() }
        .confirm("\(t[.delete_]): \(name)", t[.discardWorkoutBody], action: t[.delete_], shown: Binding { deleting != nil } set: { if !$0 { deleting = nil } }) {
            if let id = deleting?.id { app.core.milestones.delete(id: id) }
        }
    }
}

private struct MilestoneSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var kind = MilestoneKind.lift
    @State private var exercise: Exercise?
    @State private var activity = ActivityType.running
    @State private var number = ""
    @State private var byDay = false
    @State private var day = Date.now
    @State private var searching = false
    @State private var problem: MilestoneBook.Problem?

    private static let far: [ActivityType] = [.running, .walking, .cycling, .mountainbiking, .hiking, .swimming, .rowing]
    private var value: Double? { app.t.parse(text: number)?.doubleValue }

    var body: some View {
        let t = app.t
        let ready = value != nil && (kind != .lift || exercise != nil)
        SheetFrame(title: t[.milestoneNew], action: t[.save], enabled: ready, onAction: save) {
            Form {
                Section(t[.milestoneTarget]) {
                    Choices(items: app.core.milestones.kinds(), isOn: { $0 == kind }, name: { t.name(value: $0) }) {
                        kind = $0
                        number = ""
                    }
                    if kind == .lift {
                        Button { searching = true } label: { LabeledContent(t.name(value: MilestoneKind.lift), value: exercise?.name ?? t[.choose]) }.tint(Palette.ink)
                    }
                    if kind == .distance { Choices(items: Self.far, isOn: { $0 == activity }, name: { t.name(value: $0) }) { activity = $0 } }
                    NumberField(label: kind == .distance ? t[.distance] : t.name(value: Metric.weight), text: $number, unit: kind == .distance ? "km" : "kg")
                }
                Section {
                    Toggle(t[.milestoneBy], isOn: $byDay)
                    if byDay { DatePicker(t[.dateLabel], selection: $day, in: days, displayedComponents: .date) }
                } footer: {
                    if let problem { Text(t.name(value: problem)).font(.subheadline).foregroundStyle(Palette.danger) }
                }
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .sheet(isPresented: $searching) { ExercisePicker(title: t.name(value: MilestoneKind.lift)) { exercise = $0 } }
        .onChange(of: [number, "\(byDay)", "\(day)", kind.name]) { problem = nil }
        .onAppear {
            day = days.lowerBound.addingTimeInterval(83 * 86400)
            activity = app.core.profiles.profile()?.activities.first { Self.far.contains($0) } ?? .running
        }
    }

    private var days: ClosedRange<Date> {
        let tomorrow = Date(ms: app.core.nowMs).addingTimeInterval(86400)
        return tomorrow...tomorrow.addingTimeInterval(5 * 365 * 86400)
    }

    private func save() {
        guard let value else { return }
        let book = app.core.milestones
        let by = byDay ? Day.from(day) : nil
        switch kind {
        case .weight: problem = book.addWeight(kg: value, by: by)
        case .distance: problem = book.addDistance(type: activity, metres: value * 1000, by: by)
        default:
            guard let exercise else { return }
            problem = book.addLift(exercise: exercise, kg: value, by: by)
        }
        if problem == nil { dismiss() }
    }
}
