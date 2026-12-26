import CadansCore
import SwiftUI

/// A week to look back at: how much somebody moved, and a card for every part of the app that has something to tell.
struct WeekScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var back: Int
    @State private var week: Week?
    @State private var sharing = false

    init(back: Int) { _back = State(initialValue: back) }

    var body: some View {
        let t = app.t
        Page(title: t[.weekTitle]) {
            if let week {
                HStack {
                    IconButton(symbol: "chevron.backward", label: t[.weekBefore]) { back += 1 }
                    Text(t.weekTitle(week: week)).look(.title).multilineTextAlignment(.center).frame(maxWidth: .infinity, minHeight: 48)
                    IconButton(symbol: "chevron.forward", label: t[.weekAfter]) { back -= 1 }.disabled(back == 0)
                }
                if week.empty { EmptyNote(text: t[.weekEmpty]) } else {
                    if week.movedMinutes >= 1 { Rolling(t.duration(minutes: Int32(week.movedMinutes.rounded()))) }
                    Text(t.headline(week: week)).look(.title).padding(.bottom, 16)
                    WeekRhythm(days: week.days.map { DayValue(day: $0.day, value: $0.moved) }, today: app.core.today)
                }
            }
        } side: {
            if let week, !week.empty { cards(week) }
        }
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                if let week, !week.parts.isEmpty { Button(t[.share], systemImage: "square.and.arrow.up") { sharing = true } }
            }
        }
        .reads($week, key: Shown(back: back, social: app.social?.hash ?? 0)) { try $0.reports.week(back: Int32(back)) }
        .sheet(isPresented: $sharing) { if let week { ShareWeek(week: week) } }
    }

    private struct Shown: Hashable {
        let back: Int
        let social: Int
    }

    @ViewBuilder
    private func cards(_ week: Week) -> some View {
        let t = app.t
        let training = week.figures(group: .training)
        let movement = week.figures(group: .movement)
        VStack(spacing: 14) {
            if !training.isEmpty || !movement.isEmpty {
                Slab(hue: .training) {
                    Text(t.name(value: ReportGroup.training)).look(.name)
                    if let workouts = week.figure(kind: .workouts) {
                        Headline(t.workouts(count: Int32(workouts.value)), .headline)
                        before(workouts)
                    }
                    if week.planned > 0 { Line(label: t[.weekPlanned], value: t.with(key: .weekOf, first: week.plannedDone, second: week.planned)) }
                    figures(training.filter { $0.kind != .workouts } + movement)
                }
            }
            if !week.challenges.isEmpty { challenges(week.challenges) }
            if let sleep = week.figure(kind: .sleep) { slept(week, sleep) }
            let food = week.figures(group: .food)
            if !food.isEmpty {
                Slab(hue: .food) {
                    Text(t.name(value: ReportGroup.food)).look(.name)
                    figures(food)
                }
            }
            if !week.records.isEmpty || !week.milestones.isEmpty {
                Slab(hue: .night) {
                    Text(t[.weekProud]).look(.name)
                    Rows(week.records, id: \.exerciseId) { Line(label: $0.name, value: t.record(record: $0), note: t.recordBefore(record: $0)) }
                    Rows(week.milestones, id: \.id) { Line(label: t.title(milestone: $0), value: "") }
                }
            }
        }
        .padding(.top, 14)
        Button(t[.linksTitle]) { router.open(.links) }.soft().padding(.top, 20)
    }

    @ViewBuilder
    private func before(_ figure: ReportFigure) -> some View {
        if let old = figure.before { Quiet(app.t.with(key: .reportBefore, first: app.t.figure(kind: figure.kind, value: old.doubleValue))) }
    }

    private func figures(_ figures: [ReportFigure]) -> some View {
        let t = app.t
        return Rows(figures, id: \.kind) { figure in
            Line(label: t.name(value: figure.kind), value: t.figure(kind: figure.kind, value: figure.value), note: figure.before.map { t.with(key: .reportBefore, first: t.figure(kind: figure.kind, value: $0.doubleValue)) })
        }
    }

    private func challenges(_ challenges: [WeekChallenge]) -> some View {
        let t = app.t
        return Slab(hue: .friends) {
            Text(t[.challenges]).look(.name)
            Headline(t.with(key: .weekOf, first: challenges.reduce(0) { $0 + $1.met }, second: challenges.reduce(0) { $0 + $1.asked }), .headline)
            Rows(challenges, id: \.challenge.id) { one in
                Button { router.open(.challenge(one.challenge.id)) } label: { Line(label: t.title(challenge: one.challenge), value: t.with(key: .weekOf, first: one.met, second: one.asked)) }.pressable()
            }
        }
    }

    private func slept(_ week: Week, _ average: ReportFigure) -> some View {
        let t = app.t
        let nights = week.days.compactMap { $0.asleepMinutes?.doubleValue }
        return Slab(hue: .sky) {
            Text(t.name(value: ReportKind.sleep)).look(.name)
            HStack(spacing: 16) {
                VStack(alignment: .leading, spacing: 4) {
                    Headline(t.figure(kind: average.kind, value: average.value), .headline)
                    Quiet(t.with(key: .weekGoal, first: t.duration(minutes: week.sleepGoalMinutes)))
                    before(average)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if nights.count > 1 { Bars(values: nights).frame(width: 116).accessibilityHidden(true) }
            }
        }
    }
}

/// What friends get to see is chosen before anything leaves the phone. Sleep and food start switched off.
private struct ShareWeek: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.dismiss) private var dismiss
    let week: Week
    @State private var shown: Set<WeekPart>

    init(week: Week) {
        self.week = week
        _shown = State(initialValue: Set(week.parts.filter { $0 == .training || $0 == .challenges }))
    }

    var body: some View {
        let t = app.t
        let card = app.core.reports.weekCard(week: week, shown: shown)
        Drawer {
            Headline(t[.share], .subhead)
            Quiet(t[.weekShows])
            Choices(items: week.parts, isOn: { shown.contains($0) }, name: { t.name(value: $0) }) { part in
                if shown.contains(part) { shown.remove(part) } else { shown.insert(part) }
            }
            if let words = t.text(card: card).nonEmpty { Text(words).look(.name) }
            if app.social?.me != nil {
                Go(t[.weekShare], symbol: "paperplane.fill") {
                    dismiss()
                    router.open(.newPost(group: nil, challenge: nil, card: card))
                }
                .disabled(shown.isEmpty)
            }
            ShareLink(item: t.weekText(week: week, shown: shown)) { Text(t[.weekSend]) }.soft().disabled(shown.isEmpty)
        }
    }
}
