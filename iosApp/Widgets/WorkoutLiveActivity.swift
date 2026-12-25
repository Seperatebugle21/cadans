import ActivityKit
import SwiftUI
import WidgetKit

/// Dark on every phone, like the panel under a workout.
private let night = Hue.night.ground(evening: false)

struct WorkoutLiveActivity: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: WorkoutAttributes.self) { context in
            LockScreen(context: context)
                .padding(16)
                .activityBackgroundTint(night.field)
                .activitySystemActionForegroundColor(night.ink)
                .widgetURL(URL(string: "cadans://workout"))
        } dynamicIsland: { context in
            let rest = context.state.runs(at: .now)
            return DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    Label(rest == nil ? context.attributes.name : context.state.held(at: .now) ?? context.attributes.restLabel, systemImage: rest == nil ? "dumbbell.fill" : "timer").font(Look.label.font).foregroundStyle(night.pop).lineLimit(1)
                }
                DynamicIslandExpandedRegion(.trailing) { Clock(context: context).font(Look.small.font) }
                DynamicIslandExpandedRegion(.bottom) {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(context.state.next ?? context.state.progress).font(Look.note.font).lineLimit(1).frame(maxWidth: .infinity, alignment: .leading)
                        if rest != nil, context.state.held(at: .now) == nil { RestButtons(context: context) }
                    }
                }
            } compactLeading: {
                Image(systemName: rest == nil ? "dumbbell.fill" : "timer").foregroundStyle(night.pop)
            } compactTrailing: {
                if rest == nil { Text("\(context.state.done)/\(context.state.all)").monospacedDigit() } else { Clock(context: context).frame(maxWidth: 48) }
            } minimal: {
                Image(systemName: rest == nil ? "dumbbell.fill" : "timer").foregroundStyle(night.pop)
            }
            .widgetURL(URL(string: "cadans://workout"))
        }
    }
}

private extension WorkoutAttributes.ContentState {
    /// The pause or the set that runs, as long as it has not ended. After a pause that is what follows by itself.
    func runs(at date: Date) -> ClosedRange<Date>? {
        guard let restStarts, let restEnds, restStarts <= restEnds else { return nil }
        if restEnds > date { return restStarts...restEnds }
        guard let followsUntil, followsUntil > date, restEnds <= followsUntil else { return nil }
        return restEnds...followsUntil
    }

    /// What is held at that moment.
    func held(at date: Date) -> String? {
        if let held { return held }
        guard let restEnds, let followsUntil, restEnds <= date, followsUntil > date else { return nil }
        return follows
    }
}

/// Counts down the pause or the set, or up from the start of the workout.
private struct Clock: View {
    let context: ActivityViewContext<WorkoutAttributes>

    var body: some View {
        Group {
            if let rest = context.state.runs(at: .now) {
                Text(timerInterval: rest, countsDown: true)
            } else {
                Text(context.attributes.started, style: .timer)
            }
        }
        .monospacedDigit()
        .multilineTextAlignment(.trailing)
    }
}

private struct RestButtons: View {
    let context: ActivityViewContext<WorkoutAttributes>

    var body: some View {
        HStack(spacing: 8) {
            Button(intent: MoreRestIntent()) { Text(context.attributes.moreLabel).frame(maxWidth: .infinity) }
            Button(intent: SkipRestIntent()) { Text(context.attributes.skipLabel).frame(maxWidth: .infinity) }
        }
        .font(Look.label.font)
        .buttonStyle(.bordered)
        .buttonBorderShape(.capsule)
        .controlSize(.large)
        .tint(night.pop)
        .lineLimit(1)
    }
}

private struct LockScreen: View {
    let context: ActivityViewContext<WorkoutAttributes>

    var body: some View {
        let state = context.state
        let runs = state.runs(at: .now) != nil
        let held = state.held(at: .now)
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .firstTextBaseline) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(held ?? (runs ? context.attributes.restLabel : context.isStale && state.restEnds != nil ? context.attributes.restOverLabel : context.attributes.name)).look(.name).foregroundStyle(night.ink)
                    Text(held == nil ? state.next ?? state.progress : state.progress).look(.note).foregroundStyle(night.quiet).lineLimit(1)
                }
                Spacer(minLength: 12)
                Clock(context: context).font(Look.medium.font).foregroundStyle(runs ? night.pop : night.ink).frame(maxWidth: 130, alignment: .trailing)
            }
            if runs, held == nil { RestButtons(context: context) } else {
                ProgressView(value: Double(state.done), total: Double(max(state.all, 1))).tint(night.pop).accessibilityLabel(state.progress)
            }
        }
    }
}
