import CadansCore
import SwiftUI

struct RoutineEditor: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let id: String?
    @State private var routine: Routine?
    @State private var adding = false

    var body: some View {
        let t = app.t
        Form {
            if let routine {
                TextField(t[.routineName], text: Binding { routine.name } set: { self.routine = routine.with(name: $0) })
                ForEach(Array(routine.exercises.enumerated()), id: \.element.id) { index, exercise in
                    Section { PlannedExercise(exercise: exercise) { change(index, $0) } } header: { header(routine, index) }
                }
                Button(t[.addExercise], systemImage: "plus") { adding = true }
            }
        }
        .scrollDismissesKeyboard(.interactively)
        .navigationTitle(t[id == nil ? .theNewRoutine : .edit])
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button(t[.save]) {
                    if let routine { app.core.training.saveRoutine(routine: routine.with(name: routine.name.trimmed)) }
                    dismiss()
                }
                .disabled(routine?.name.trimmed.nonEmpty == nil)
            }
        }
        .sheet(isPresented: $adding) {
            ExercisePicker(title: t[.addExercise]) { exercise in
                if let routine { set(routine.exercises + [app.core.training.planned(exercise: exercise)]) }
            }
        }
        .onAppear { if routine == nil { routine = id.flatMap { app.core.training.routine(id: $0) } ?? app.core.training.doNewRoutine(name: "") } }
    }

    private func set(_ exercises: [RoutineExercise]) { routine = routine?.with(exercises: exercises) }

    private func change(_ index: Int, _ exercise: RoutineExercise) {
        guard var list = routine?.exercises, list.indices.contains(index) else { return }
        list[index] = exercise
        set(list)
    }

    private func header(_ routine: Routine, _ index: Int) -> some View {
        let t = app.t
        let list = routine.exercises
        let exercise = list[index]
        let last = index == list.count - 1
        let linked = Supersets.shared.linked(list: list, index: Int32(index))
        return HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(exercise.name).font(.headline).foregroundStyle(Palette.ink)
                if exercise.group != nil { Quiet(t[.superset]) }
            }
            Spacer()
            Menu {
                if index > 0 { Button(t[.moveUp], systemImage: "arrow.up") { set(Supersets.shared.move(list: list, index: Int32(index), by: -1)) } }
                if !last {
                    Button(t[.moveDown], systemImage: "arrow.down") { set(Supersets.shared.move(list: list, index: Int32(index), by: 1)) }
                    Button(t[linked ? .leaveSuperset : .supersetWithNext], systemImage: "link") { set(Supersets.shared.link(list: list, index: Int32(index), on: !linked)) }
                }
                Button(t[.removeExercise], systemImage: "trash", role: .destructive) { set(Supersets.shared.tidy(list: list.filter { $0.id != exercise.id })) }
            } label: { Image(systemName: "ellipsis").frame(width: 44, height: 44).contentShape(Rectangle()) }
                .accessibilityLabel("\(t[.more]): \(exercise.name)")
        }
        .textCase(nil)
    }
}

/// The fields keep what was typed, also while it is not a valid number yet.
private struct PlannedExercise: View {
    @Environment(AppModel.self) private var app
    let exercise: RoutineExercise
    let onChange: (RoutineExercise) -> Void
    @State private var sets = ""
    @State private var low = ""
    @State private var high = ""
    @State private var rest = ""

    var body: some View {
        let t = app.t
        let wrong = t[.checkNumber]
        let reps = validReps
        Group {
            NumberField(label: t[.sets], text: $sets, whole: true, problem: (1...20).contains(Int(sets) ?? 0) ? nil : wrong)
            NumberField(label: t[.repsFrom], text: $low, whole: true, problem: reps == nil ? wrong : nil)
            NumberField(label: t[.repsTo], text: $high, whole: true)
            NumberField(label: t[.rest], text: $rest, unit: "s", whole: true)
        }
        .onChange(of: [sets, low, high, rest]) { apply() }
        .onAppear {
            guard sets.isEmpty else { return }
            sets = "\(exercise.sets)"
            low = "\(exercise.reps.low)"
            high = "\(exercise.reps.high)"
            rest = "\(exercise.restSeconds)"
        }
    }

    private var validReps: ClosedRange<Int>? {
        guard let from = Int(low), let to = Int(high), from >= 1, to >= from, to <= 100 else { return nil }
        return from...to
    }

    private func apply() {
        guard let reps = validReps else { return }
        let count = Int(sets).flatMap { (1...20).contains($0) ? $0 : nil }
        let pause = Int(rest).flatMap { (0...900).contains($0) ? $0 : nil }
        let new = exercise.with(sets: count, reps: RepRange(low: Int32(reps.lowerBound), high: Int32(reps.upperBound)), restSeconds: pause)
        if new != exercise { onChange(new) }
    }
}
