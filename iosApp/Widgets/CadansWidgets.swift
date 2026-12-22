import SwiftUI
import WidgetKit

@main
struct CadansWidgets: WidgetBundle {
    var body: some Widget {
        FoodWidget()
        TrainingWidget()
        WorkoutLiveActivity()
    }
}

struct SnapshotEntry: TimelineEntry {
    let date: Date
    let snapshot: Snapshot?

    /// Yesterday's meals do not count today, even when the app was not opened yet.
    var isToday: Bool { snapshot.map { Calendar.current.isDate($0.day, inSameDayAs: date) } ?? false }
}

struct SnapshotProvider: TimelineProvider {
    func placeholder(in context: Context) -> SnapshotEntry { SnapshotEntry(date: .now, snapshot: .example) }

    func getSnapshot(in context: Context, completion: @escaping (SnapshotEntry) -> Void) {
        completion(SnapshotEntry(date: .now, snapshot: Snapshot.read() ?? (context.isPreview ? .example : nil)))
    }

    /// The app reloads the widgets after every change. Only midnight comes without one.
    func getTimeline(in context: Context, completion: @escaping (Timeline<SnapshotEntry>) -> Void) {
        let snapshot = Snapshot.read()
        let midnight = Calendar.current.startOfDay(for: .now.addingTimeInterval(86_400))
        completion(Timeline(entries: [SnapshotEntry(date: .now, snapshot: snapshot), SnapshotEntry(date: midnight, snapshot: snapshot)], policy: .atEnd))
    }
}

private extension Snapshot {
    /// Only shown in the widget gallery and while loading, where the system asks for an example.
    static let example = Snapshot(
        day: .now,
        food: Food(title: String(localized: "WidgetFoodTitle"), energy: 1240, goal: 2300, energyText: "1240", goalText: "/ 2300 kcal", proteinText: "84 / 140 g", freshEnergyText: "0", freshProteinText: "0 / 140 g"),
        training: Training(title: String(localized: "WidgetTrainingTitle"), name: "Full body A", weekStart: .now, minutes: [55, 0, 48, 0, 0, 0, 0], letters: ["M", "T", "W", "T", "F", "S", "S"], spoken: "")
    )
}

private struct OpenApp: View {
    var body: some View {
        Text("WidgetEmpty").font(.subheadline).foregroundStyle(Palette.quiet).multilineTextAlignment(.leading).frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    }
}

// MARK: Food

struct FoodWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "food", provider: SnapshotProvider()) { entry in
            FoodWidgetView(entry: entry).containerBackground(Palette.raised, for: .widget).widgetURL(URL(string: "cadans://food"))
        }
        .configurationDisplayName("WidgetFoodTitle")
        .description("WidgetFoodBody")
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryCircular, .accessoryRectangular, .accessoryInline])
    }
}

private struct FoodWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: SnapshotEntry

    var body: some View {
        if let food = entry.snapshot?.food {
            let energy = entry.isToday ? food.energyText : food.freshEnergyText
            let protein = entry.isToday ? food.proteinText : food.freshProteinText
            let share = food.goal.map { $0 > 0 && entry.isToday ? min(Double(food.energy) / Double($0), 1) : 0 }
            switch family {
            case .accessoryInline: Label("\(energy) \(food.goalText)", systemImage: "fork.knife")
            case .accessoryCircular:
                Gauge(value: share ?? 0) { Image(systemName: "fork.knife") } currentValueLabel: { Text(energy).minimumScaleFactor(0.6) }
                    .gaugeStyle(share == nil ? AnyGaugeStyle(.accessoryCircular) : AnyGaugeStyle(.accessoryCircularCapacity))
                    .accessibilityLabel("\(food.title): \(energy) \(food.goalText)")
            case .accessoryRectangular:
                VStack(alignment: .leading, spacing: 2) {
                    Label(food.title, systemImage: "fork.knife").font(.headline).widgetAccentable()
                    Text("\(energy) \(food.goalText)")
                    if let share { ProgressView(value: share) } else { Text(protein) }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityElement(children: .combine)
            default:
                VStack(alignment: .leading, spacing: 6) {
                    Label(food.title, systemImage: "fork.knife").font(.footnote.weight(.semibold)).foregroundStyle(Palette.quiet).lineLimit(1)
                    Spacer(minLength: 0)
                    VStack(alignment: .leading, spacing: 0) {
                        Text(energy).font(.figureLarge).minimumScaleFactor(0.6).lineLimit(1).foregroundStyle(Palette.ink)
                        Text(food.goalText).font(.footnote).foregroundStyle(Palette.quiet)
                    }
                    if let share {
                        GeometryReader { room in
                            Capsule().fill(Palette.fuel.opacity(0.2)).overlay(alignment: .leading) { Capsule().fill(Palette.fuel).frame(width: room.size.width * share) }.clipShape(Capsule())
                        }
                        .frame(height: 8)
                        .widgetAccentable()
                    }
                    Text(protein).font(.footnote).foregroundStyle(Palette.ink).lineLimit(1).minimumScaleFactor(0.8)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityElement(children: .combine)
            }
        } else if family == .accessoryInline || family == .accessoryCircular { Image(systemName: "fork.knife") } else { OpenApp() }
    }
}

private struct AnyGaugeStyle: GaugeStyle {
    private let make: (Configuration) -> AnyView
    init(_ style: some GaugeStyle) { make = { AnyView(style.makeBody(configuration: $0)) } }
    func makeBody(configuration: Configuration) -> some View { make(configuration) }
}

// MARK: Training

struct TrainingWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "training", provider: SnapshotProvider()) { entry in
            TrainingWidgetView(entry: entry).containerBackground(Palette.raised, for: .widget).widgetURL(URL(string: "cadans://training"))
        }
        .configurationDisplayName("WidgetTrainingTitle")
        .description("WidgetTrainingBody")
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryRectangular])
    }
}

private struct TrainingWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: SnapshotEntry

    var body: some View {
        if let training = entry.snapshot?.training {
            let days = Calendar.current.dateComponents([.day], from: Calendar.current.startOfDay(for: training.weekStart), to: entry.date).day ?? 0
            let minutes = days < 7 ? training.minutes : Array(repeating: 0, count: 7)
            VStack(alignment: .leading, spacing: 4) {
                Label(training.title, systemImage: "dumbbell.fill").font(family == .accessoryRectangular ? .headline : .footnote.weight(.semibold)).foregroundStyle(family == .accessoryRectangular ? Palette.ink : Palette.quiet).lineLimit(1).widgetAccentable()
                Text(training.name).font(family == .accessoryRectangular ? .body : .headline).foregroundStyle(Palette.ink).lineLimit(2).minimumScaleFactor(0.8)
                if family != .accessoryRectangular {
                    Spacer(minLength: 4)
                    Rhythm(minutes: minutes, letters: training.letters, today: days % 7)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("\(training.title): \(training.name). \(days < 7 ? training.spoken : "")")
        } else { OpenApp() }
    }
}

private struct Rhythm: View {
    let minutes: [Double]
    let letters: [String]
    let today: Int

    var body: some View {
        let top = max(minutes.max() ?? 0, 45)
        HStack(alignment: .bottom, spacing: 0) {
            ForEach(Array(zip(minutes, letters).enumerated()), id: \.offset) { index, day in
                VStack(spacing: 4) {
                    RoundedRectangle(cornerRadius: 2).fill(day.0 > 0 ? Palette.train : Palette.rule).frame(width: 9, height: day.0 > 0 ? 8 + 32 * day.0 / top : 3).widgetAccentable(day.0 > 0)
                    Text(day.1).font(.caption2.weight(index == today ? .bold : .regular)).foregroundStyle(index == today ? Palette.ink : Palette.quiet)
                }
                .frame(maxWidth: .infinity)
            }
        }
    }
}
