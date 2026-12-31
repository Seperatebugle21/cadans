import CadansCore
import SwiftUI

struct ExerciseLibrary: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router

    var body: some View { ExerciseSearch(title: app.t[.exerciseLibrary]) { router.open(.exercise($0.id)) } }
}

/// The same search on top of a workout or routine.
struct ExercisePicker: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.ground) private var ground
    let title: String
    let onPick: (Exercise) -> Void

    var body: some View {
        NavigationStack {
            ExerciseSearch(title: title) {
                onPick($0)
                dismiss()
            }
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button(app.t[.cancel]) { dismiss() } } }
        }
        .sheetLook(ground)
    }
}

private struct ExerciseSearch: View {
    @Environment(AppModel.self) private var app
    let title: String
    let onPick: (Exercise) -> Void
    @State private var text = ""
    @State private var muscle: Muscle?
    @State private var equipment: Equipment?
    @State private var found: [Exercise]?
    @State private var creating = false

    private struct Search: Hashable {
        let text: String
        let muscle: Muscle?
        let equipment: Equipment?
    }

    var body: some View {
        let t = app.t
        SearchPage(title: title, prompt: t[.search], text: $text) {
            Flow {
                FilterMenu(label: t[.mainMuscles], value: $muscle, options: Muscle.entries)
                FilterMenu(label: t[.equipmentLabel], value: $equipment, options: Equipment.entries)
            }
            if let found {
                Quiet(t.with(key: .exerciseCount, first: found.count)).padding(.vertical, 10)
                if found.isEmpty, let name = text.trimmed.nonEmpty { Button(t.with(key: .createNamed, first: name)) { creating = true }.filled() }
                Rows(found, id: \.id) { exercise in
                    Button { onPick(exercise) } label: { ExerciseRow(exercise: exercise) }.pressable()
                }
            }
        }
        .toolbar { ToolbarItem(placement: .topBarTrailing) { Button(t[.theNewExercise], systemImage: "plus") { creating = true } } }
        .reads($found, key: Search(text: text, muscle: muscle, equipment: equipment)) { try $0.training.findExercises(text: text, muscle: muscle, equipment: equipment) }
        .sheet(isPresented: $creating) { NewExercise(name: text.trimmed) { onPick($0) } }
    }
}

/// A pill that opens a list, and is filled while something is chosen.
private struct FilterMenu<Value: Hashable & KotlinEnum<Value>>: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let label: String
    @Binding var value: Value?
    let options: [Value]

    var body: some View {
        Menu {
            Picker(label, selection: $value) {
                Text(app.t[.all]).tag(Value?.none)
                ForEach(options, id: \.self) { Text(app.t.name(value: $0)).tag(Value?.some($0)) }
            }
        } label: {
            HStack(spacing: 8) {
                Text(value.map { app.t.name(value: $0) } ?? label).look(.label)
                Image(systemName: "chevron.down").font(.system(size: 13, weight: .heavy))
            }
            .padding(.horizontal, 18)
            .frame(minHeight: 48)
            .foregroundStyle(value == nil ? ground.ink : ground.onAction)
            .background(value == nil ? ground.panel : ground.action, in: Capsule())
            .contentShape(Capsule())
        }
    }
}

struct ExerciseRow: View {
    @Environment(AppModel.self) private var app
    let exercise: Exercise

    var body: some View {
        let t = app.t
        Entry(title: exercise.name, note: [exercise.primary.map { t.name(value: $0) }.joined(separator: ", "), exercise.equipment.map { t.name(value: $0) }].compactMap { $0?.nonEmpty }.joined(separator: " · "))
    }
}

private struct NewExercise: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State var name: String
    let onCreated: (Exercise) -> Void
    @State private var equipment: Equipment? = .bodyweight
    @State private var primary: Set<Muscle> = []
    @State private var compound = false
    @State private var timed = false

    init(name: String, onCreated: @escaping (Exercise) -> Void) {
        _name = State(initialValue: name)
        self.onCreated = onCreated
    }

    var body: some View {
        let t = app.t
        SheetFrame(title: t[.theNewExercise], action: t[.save], enabled: name.trimmed.nonEmpty != nil && !primary.isEmpty, onAction: save) {
            Fields {
                Words(t[.nameLabel], text: $name)
                Part(t[.mainMuscles]) {
                    Choices(items: Muscle.entries, isOn: { primary.contains($0) }, name: { t.name(value: $0) }) { primary.formSymmetricDifference([$0]) }
                }
                Part(t[.equipmentLabel]) {
                    Choices(items: Equipment.entries, isOn: { equipment == $0 }, name: { t.name(value: $0) }) { equipment = $0 }
                }
                Part(t[.countIn]) { CountIn(timed: timed) { timed = $0 } }
                Toggle(t[.compoundLabel], isOn: $compound)
            }
        }
    }

    private func save() {
        let made = app.core.training.createExercise(name: name.trimmed, equipment: equipment, primary: Muscle.entries.filter(primary.contains), secondary: [], compound: compound, timed: timed)
        dismiss()
        onCreated(made)
    }
}

/// Repetitions or seconds.
struct CountIn: View {
    @Environment(AppModel.self) private var app
    let timed: Bool
    let pick: (Bool) -> Void

    var body: some View {
        Segments(items: [false, true], selected: timed, name: { app.t[$0 ? .seconds : .repsLong] }) { if $0 != timed { pick($0) } }
    }
}

struct ExerciseScreen: View {
    private struct Found {
        let exercise: Exercise?
        let drawing: Drawing?
        let guide: Guide?
        let progress: [ProgressPoint]
        let alternatives: [Exercise]
    }

    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let id: String
    @State private var data: Found?
    @State private var deleting = false

    var body: some View {
        let t = app.t
        Page(title: data?.exercise?.name ?? "") {
            if let data, let exercise = data.exercise {
                if let drawing = data.drawing { ExercisePicture(exercise: exercise, drawing: drawing) }
                Block(title: t[.technique]) {
                    if let guide = data.guide {
                        Text(guide.how).fixedSize(horizontal: false, vertical: true)
                        Text(verbatim: "\(t[.watchOut]): \(guide.watch)").fontWeight(.semibold).fixedSize(horizontal: false, vertical: true).padding(.top, 8)
                    } else {
                        ForEach(t.cues(value: exercise.movement), id: \.self) { cue in
                            HStack(alignment: .firstTextBaseline, spacing: 10) {
                                Text(verbatim: "•").accessibilityHidden(true)
                                Text(cue)
                            }
                            .padding(.vertical, 3)
                        }
                    }
                    Quiet(t[.cueSafety]).padding(.top, 6)
                }
                AddExtra(exercise: exercise).padding(.top, 14)
                progress(data.progress)
                Line(label: t[.mainMuscles], value: exercise.primary.map { t.name(value: $0) }.joined(separator: ", "))
                if !exercise.secondary.isEmpty { Line(label: t[.alsoWorks], value: exercise.secondary.map { t.name(value: $0) }.joined(separator: ", ")) }
                if let equipment = exercise.equipment { Line(label: t[.equipmentLabel], value: t.name(value: equipment)) }
                if exercise.custom { Block(title: t[.countIn]) { CountIn(timed: exercise.timed) { app.core.training.count(own: exercise, timed: $0) } } }
                if !data.alternatives.isEmpty {
                    Heading(title: t[.alternatives])
                    Rows(data.alternatives, id: \.id) { other in
                        Leads(.exercise(other.id), other.name, note: other.equipment.map { t.name(value: $0) })
                    }
                }
            }
        }
        .toolbar { ToolbarItem(placement: .topBarTrailing) { if data?.exercise?.custom == true { Button(t[.delete_], systemImage: "trash") { deleting = true } } } }
        .reads($data) { core in
            let exercise = try core.training.exercise(id: id)
            return try Found(exercise: exercise, drawing: exercise.flatMap { try core.training.drawing(exercise: $0) }, guide: exercise.flatMap { try core.training.guide(exercise: $0) }, progress: core.training.progress(exerciseId: id), alternatives: Array(core.training.alternatives(id: id).prefix(6)))
        }
        .confirm(t[.delete_], t[.discardWorkoutBody], action: t[.delete_], shown: $deleting) {
            app.core.training.deleteExercise(id: id)
            dismiss()
        }
    }

    @ViewBuilder
    private func progress(_ points: [ProgressPoint]) -> some View {
        let t = app.t
        let ofMax = points.contains { $0.estimatedMaxKg != nil }
        let ofTime = !ofMax && points.last?.topSeconds != nil
        let ofReps = !ofMax && !ofTime && points.contains { $0.topReps != nil }
        if ofMax || ofReps || ofTime {
            Block(title: t[ofMax ? .recordEstimatedMax : ofTime ? .recordLongestHold : .recordMostReps]) {
                SeriesChart(
                    title: t[.progress],
                    points: points.map { point in
                        let value = ofMax ? point.estimatedMaxKg?.doubleValue : ofTime ? point.topSeconds?.doubleValue : point.topReps?.doubleValue
                        return Point(x: Double(point.day.toEpochDays()), label: t.date(day: point.day), value: value)
                    }.filter { $0.value != nil },
                    format: { ofMax ? t.kg(value: $0) : ofTime ? t.held(seconds: Int32($0.rounded())) : t.with(key: .repsCount, first: t.number(value: $0, decimals: 0)) },
                    scale: ofMax ? .tenths : ofTime ? .seconds : .whole
                )
                if ofMax { Quiet(t[.estimatedMaxNote]) }
                Leads(.record(id), t[.records], note: t[.recordAll], symbol: "trophy")
            }
        }
    }
}
