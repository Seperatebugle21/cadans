import ActivityKit
import SwiftUI
import WidgetKit

struct WorkoutLiveActivity: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: WorkoutAttributes.self) { context in
            LockScreen(context: context)
                .padding(16)
                .activityBackgroundTint(Palette.raised)
                .activitySystemActionForegroundColor(Palette.ink)
                .widgetURL(URL(string: "cadans://workout"))
        } dynamicIsland: { context in
            let rest = context.state.rest(at: .now)
            return DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    Label(rest == nil ? context.attributes.name : context.attributes.restLabel, systemImage: rest == nil ? "dumbbell.fill" : "timer").font(.headline).foregroundStyle(Palette.live).lineLimit(1)
                }
                DynamicIslandExpandedRegion(.trailing) { Clock(context: context).font(.figureSmall) }
                DynamicIslandExpandedRegion(.bottom) {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(context.state.next ?? context.state.progress).font(.subheadline).lineLimit(1).frame(maxWidth: .infinity, alignment: .leading)
                        if rest != nil { RestButtons(context: context) }
                    }
                }
            } compactLeading: {
                Image(systemName: rest == nil ? "dumbbell.fill" : "timer").foregroundStyle(Palette.live)
            } compactTrailing: {
                if rest == nil { Text("\(context.state.done)/\(context.state.all)").monospacedDigit() } else { Clock(context: context).frame(maxWidth: 48) }
            } minimal: {
                Image(systemName: rest == nil ? "dumbbell.fill" : "timer").foregroundStyle(Palette.live)
            }
            .widgetURL(URL(string: "cadans://workout"))
        }
    }
}

private extension WorkoutAttributes.ContentState {
    /// The pause, as long as it has not ended.
    func rest(at date: Date) -> ClosedRange<Date>? {
        guard let restStarts, let restEnds, restEnds > date, restStarts <= restEnds else { return nil }
        return restStarts...restEnds
    }
}

/// Counts down the pause, or up from the start of the workout.
private struct Clock: View {
    let context: ActivityViewContext<WorkoutAttributes>

    var body: some View {
        Group {
            if let rest = context.state.rest(at: .now), !context.isStale {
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
        .buttonStyle(.bordered)
        .tint(Palette.live)
        .lineLimit(1)
    }
}

private struct LockScreen: View {
    let context: ActivityViewContext<WorkoutAttributes>

    var body: some View {
        let state = context.state
        let resting = state.rest(at: .now) != nil && !context.isStale
        VStack(alignment: .leading, spacing: 10) {
            HStack(alignment: .firstTextBaseline) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(resting ? context.attributes.restLabel : context.isStale && state.restEnds != nil ? context.attributes.restOverLabel : context.attributes.name).font(.headline).foregroundStyle(Palette.ink)
                    Text(state.next ?? state.progress).font(.subheadline).foregroundStyle(Palette.quiet).lineLimit(1)
                }
                Spacer(minLength: 12)
                Clock(context: context).font(.figureMedium).foregroundStyle(resting ? Palette.live : Palette.ink).frame(maxWidth: 130, alignment: .trailing)
            }
            if resting { RestButtons(context: context) } else {
                ProgressView(value: Double(state.done), total: Double(max(state.all, 1))).tint(Palette.train).accessibilityLabel(state.progress)
            }
        }
    }
}
