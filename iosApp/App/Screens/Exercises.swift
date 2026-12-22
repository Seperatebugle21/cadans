import CadansCore
import SwiftUI

struct ExerciseLibrary: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router

    var body: some View {
        ExerciseSearch { router.open(.exercise($0.id)) }.navigationTitle(app.t[.exerciseLibrary]).navigationBarTitleDisplayMode(.inline)
    }
}

/// The same search on top of a workout or routine.
struct ExercisePicker: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let title: String
    let onPick: (Exercise) -> Void

    var body: some View {
        NavigationStack {
            ExerciseSearch {
                onPick($0)
                dismiss()
            }
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button(app.t[.cancel]) { dismiss() } } }
        }
    }
}

private struct ExerciseSearch: View {
    @Environment(AppModel.self) private var app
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
        List {
            Group {
                Flow {
                    filter(t[.mainMuscles], $muscle, Muscle.entries)
                    filter(t[.equipmentLabel], $equipment, Equipment.entries)
                }
                .padding(.vertical, 4)
                .listRowSeparator(.hidden)
                if let found {
                    Quiet(t.with(key: .exerciseCount, first: found.count)).listRowSeparator(.hidden)
                    if found.isEmpty, let name = text.trimmed.nonEmpty {
                        Button(t.with(key: .createNamed, first: name), systemImage: "plus") { creating = true }
                    }
                    ForEach(found, id: \.id) { exercise in
                        Button { onPick(exercise) } label: { ExerciseRow(exercise: exercise) }.buttonStyle(.plain)
                    }
                }
            }
            .listRowBackground(Color.clear)
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .background(Palette.paper.ignoresSafeArea())
        .searchable(text: $text, placement: .navigationBarDrawer(displayMode: .always), prompt: t[.search])
        .autocorrectionDisabled()
        .toolbar { Button(t[.theNewExercise], systemImage: "plus") { creating = true } }
        .reads($found, key: Search(text: text, muscle: muscle, equipment: equipment)) { $0.training.findExercises(text: text, muscle: muscle, equipment: equipment) }
        .sheet(isPresented: $creating) { NewExercise(name: text.trimmed) { onPick($0) } }
    }

    private func filter<Value: Hashable & KotlinEnum<Value>>(_ label: String, _ value: Binding<Value?>, _ options: [Value]) -> some View {
        Menu {
            Picker(label, selection: value) {
                Text(app.t[.all]).tag(Value?.none)
                ForEach(options, id: \.self) { Text(app.t.name(value: $0)).tag(Value?.some($0)) }
            }
        } label: {
            HStack(spacing: 6) {
                Text(value.wrappedValue.map { app.t.name(value: $0) } ?? label)
                Image(systemName: "chevron.down").font(.caption.bold())
            }
            .padding(.horizontal, 14)
            .frame(minHeight: 44)
            .foregroundStyle(value.wrappedValue == nil ? Palette.ink : Palette.onHero)
            .background(value.wrappedValue == nil ? .clear : Palette.hero, in: Capsule())
            .overlay { Capsule().strokeBorder(value.wrappedValue == nil ? Palette.rule : .clear) }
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

    init(name: String, onCreated: @escaping (Exercise) -> Void) {
        _name = State(initialValue: name)
        self.onCreated = onCreated
    }

    var body: some View {
        let t = app.t
        SheetFrame(title: t[.theNewExercise], action: t[.save], enabled: name.trimmed.nonEmpty != nil && !primary.isEmpty, onAction: save) {
            Form {
                TextField(t[.nameLabel], text: $name)
                Section(t[.mainMuscles]) {
                    Choices(items: Muscle.entries, isOn: { primary.contains($0) }, name: { t.name(value: $0) }) { primary.formSymmetricDifference([$0]) }
                }
                Section(t[.equipmentLabel]) {
                    Choices(items: Equipment.entries, isOn: { equipment == $0 }, name: { t.name(value: $0) }) { equipment = $0 }
                }
                Toggle(t[.compoundLabel], isOn: $compound)
            }
        }
    }

    private func save() {
        let made = app.core.training.createExercise(name: name.trimmed, equipment: equipment, primary: Muscle.entries.filter(primary.contains), secondary: [], compound: compound)
        dismiss()
        onCreated(made)
    }
}

struct ExerciseScreen: View {
    private struct Found {
        let exercise: Exercise?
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
                progress(data.progress)
                Block(title: t[.technique]) {
                    ForEach(t.cues(value: exercise.movement), id: \.self) { cue in
                        HStack(alignment: .firstTextBaseline, spacing: 10) {
                            Text(verbatim: "•").accessibilityHidden(true)
                            Text(cue)
                        }
                        .padding(.vertical, 3)
                    }
                    Quiet(t[.cueSafety]).padding(.top, 6)
                }
                Line(label: t[.mainMuscles], value: exercise.primary.map { t.name(value: $0) }.joined(separator: ", "))
                if !exercise.secondary.isEmpty { Line(label: t[.alsoWorks], value: exercise.secondary.map { t.name(value: $0) }.joined(separator: ", ")) }
                if let equipment = exercise.equipment { Line(label: t[.equipmentLabel], value: t.name(value: equipment)) }
                if !data.alternatives.isEmpty {
                    Heading(title: t[.alternatives]).padding(.top, 14).listRowSeparator(.hidden)
                    ForEach(data.alternatives, id: \.id) { other in
                        NavigationLink(value: Route.exercise(other.id)) { Entry(title: other.name, note: other.equipment.map { t.name(value: $0) }) }
                    }
                }
            }
        }
        .toolbar { if data?.exercise?.custom == true { Button(t[.delete_], systemImage: "trash") { deleting = true } } }
        .reads($data) { core in
            Found(exercise: core.training.exercise(id: id), progress: core.training.progress(exerciseId: id), alternatives: Array(core.training.alternatives(id: id).prefix(6)))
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
        let ofReps = !ofMax && points.contains { $0.topReps != nil }
        if ofMax || ofReps {
            Block(title: t[ofMax ? .recordEstimatedMax : .recordMostReps]) {
                SeriesChart(
                    title: t[.progress],
                    points: points.map { Point(x: Double($0.day.toEpochDays()), label: t.date(day: $0.day), value: ofMax ? $0.estimatedMaxKg?.doubleValue : $0.topReps?.doubleValue) }.filter { $0.value != nil },
                    color: Palette.train, format: { ofMax ? t.kg(value: $0) : t.with(key: .repsCount, first: t.number(value: $0, decimals: 0)) }
                )
                if ofMax { Quiet(t[.estimatedMaxNote]) }
            }
        }
    }
}
