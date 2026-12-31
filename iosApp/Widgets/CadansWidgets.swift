import SwiftUI
import WidgetKit

@main
struct CadansWidgets: WidgetBundle {
    var body: some Widget {
        TodayWidget()
        FoodWidget()
        TrainingWidget()
        ScanWidget()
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
        training: Training(title: String(localized: "WidgetTrainingTitle"), name: "Full body A", weekStart: .now, minutes: [55, 0, 48, 0, 0, 0, 0], letters: ["M", "T", "W", "T", "F", "S", "S"], spoken: ""),
        days: [Glance(day: .now, title: String(localized: "WidgetTodayTitle"), lines: [Glance.Line(symbol: "dumbbell.fill", text: "Full body A"), Glance.Line(symbol: "trophy.fill", text: "50 push-ups")], next: nil)]
    )
}

/// The same colours as the part of the app that a widget belongs to. On the lock screen the system chooses them.
private struct Backdrop: View {
    @Environment(\.colorScheme) private var scheme
    let hue: Hue
    var body: some View { hue.ground(evening: scheme == .dark).field }
}

private struct OpenApp: View {
    let ink: Color
    var body: some View {
        Text(SharedPlace.folders.isEmpty ? "WidgetNoShare" : "WidgetEmpty").look(.label).foregroundStyle(ink).multilineTextAlignment(.leading).minimumScaleFactor(0.7).frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
    }
}

// MARK: Today

/// What there is to do today: the training, the challenges that are still open, or that it is a day of rest.
struct TodayWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "today", provider: DaysProvider()) { entry in
            TodayWidgetView(entry: entry).containerBackground(for: .widget) { Backdrop(hue: .training) }.widgetURL(URL(string: "cadans://today"))
        }
        .configurationDisplayName("WidgetTodayTitle")
        .description("WidgetTodayBody")
        .supportedFamilies([.accessoryRectangular, .accessoryInline, .systemSmall])
    }
}

/// Every midnight brings the next day, for as far as the app wrote them down.
private struct DaysProvider: TimelineProvider {
    func placeholder(in context: Context) -> SnapshotEntry { SnapshotEntry(date: .now, snapshot: .example) }

    func getSnapshot(in context: Context, completion: @escaping (SnapshotEntry) -> Void) {
        completion(SnapshotEntry(date: .now, snapshot: Snapshot.read() ?? (context.isPreview ? .example : nil)))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<SnapshotEntry>) -> Void) {
        let snapshot = Snapshot.read()
        let today = Calendar.current.startOfDay(for: .now)
        let nights = (1...6).compactMap { Calendar.current.date(byAdding: .day, value: $0, to: today) }
        completion(Timeline(entries: ([.now] + nights).map { SnapshotEntry(date: $0, snapshot: snapshot) }, policy: .atEnd))
    }
}

private struct TodayWidgetView: View {
    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var scheme
    let entry: SnapshotEntry

    var body: some View {
        let ground = Hue.training.ground(evening: scheme == .dark)
        let glance = entry.snapshot?.days?.first { Calendar.current.isDate($0.day, inSameDayAs: entry.date) }
        if let glance, let first = glance.lines.first {
            switch family {
            case .accessoryInline: Label(glance.lines.count > 1 ? "\(first.text) +\(glance.lines.count - 1)" : first.text, systemImage: first.symbol)
            case .accessoryRectangular:
                VStack(alignment: .leading, spacing: 1) {
                    Text(glance.title).font(.headline).widgetAccentable()
                    lines(glance, most: 2)
                    if glance.lines.count == 1, let next = glance.next { Text(next).font(.caption).lineLimit(1).minimumScaleFactor(0.8).foregroundStyle(.secondary) }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityElement(children: .combine)
            default:
                VStack(alignment: .leading, spacing: 6) {
                    Text(glance.title).look(.title).lineLimit(1).minimumScaleFactor(0.7)
                    lines(glance, most: 3)
                    Spacer(minLength: 0)
                    if let next = glance.next { Text(next).look(.tiny).foregroundStyle(ground.quiet).lineLimit(2).minimumScaleFactor(0.7) }
                }
                .foregroundStyle(ground.ink)
                .dynamicTypeSize(...DynamicTypeSize.xLarge)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                .accessibilityElement(children: .combine)
            }
        } else if family == .accessoryInline { Label("WidgetTodayTitle", systemImage: "sun.max.fill") } else { OpenApp(ink: family == .accessoryRectangular ? .primary : ground.ink) }
    }

    /// What does not fit is counted, so that nobody thinks that this was all.
    private func lines(_ glance: Snapshot.Glance, most: Int) -> some View {
        ForEach(Array(glance.lines.prefix(most).enumerated()), id: \.offset) { index, line in
            HStack(spacing: 5) {
                Image(systemName: line.symbol).imageScale(.small).frame(width: 18).accessibilityHidden(true)
                Text(line.text).lineLimit(1).minimumScaleFactor(0.75)
                if index == most - 1, glance.lines.count > most { Text("+\(glance.lines.count - most)").fontWeight(.bold) }
            }
            .font(family == .accessoryRectangular ? .subheadline : .callout.weight(.medium))
        }
    }
}

// MARK: Food

struct FoodWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "food", provider: SnapshotProvider()) { entry in
            FoodWidgetView(entry: entry).containerBackground(for: .widget) { Backdrop(hue: .food) }.widgetURL(URL(string: "cadans://food"))
        }
        .configurationDisplayName("WidgetFoodTitle")
        .description("WidgetFoodBody")
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryCircular, .accessoryRectangular, .accessoryInline])
    }
}

private struct FoodWidgetView: View {
    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var scheme
    let entry: SnapshotEntry

    var body: some View {
        let ground = Hue.food.ground(evening: scheme == .dark)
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
                    Text(food.title).look(.label).lineLimit(1).minimumScaleFactor(0.7)
                    Spacer(minLength: 0)
                    VStack(alignment: .leading, spacing: 0) {
                        Text(energy).look(family == .systemSmall ? .medium : .large).monospacedDigit().minimumScaleFactor(0.6).lineLimit(1).contentTransition(.numericText())
                        Text(food.goalText).look(.tiny).foregroundStyle(ground.quiet).lineLimit(1).minimumScaleFactor(0.7)
                    }
                    if let share {
                        GeometryReader { room in
                            Capsule().fill(ground.panel).overlay(alignment: .leading) { Capsule().fill(ground.mark).frame(width: max(room.size.width * share, share > 0 ? 14 : 0)) }.clipShape(Capsule())
                        }
                        .frame(height: 14)
                        .widgetAccentable()
                    }
                    Text(protein).look(.tiny).lineLimit(1).minimumScaleFactor(0.7)
                }
                .foregroundStyle(ground.ink)
                .dynamicTypeSize(...DynamicTypeSize.xLarge)
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityElement(children: .combine)
            }
        } else if family == .accessoryInline || family == .accessoryCircular { Image(systemName: "fork.knife") } else { OpenApp(ink: family == .accessoryRectangular ? .primary : ground.ink) }
    }
}

private struct AnyGaugeStyle: GaugeStyle {
    private let make: (Configuration) -> AnyView
    init(_ style: some GaugeStyle) { make = { AnyView(style.makeBody(configuration: $0)) } }
    func makeBody(configuration: Configuration) -> some View { make(configuration) }
}

// MARK: Scanning

/// One touch from the lock screen to the scanner of Coach. It shows no data, so it also works when the widgets cannot reach the app.
struct ScanWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "scan", provider: StillProvider()) { _ in
            ScanWidgetView().containerBackground(for: .widget) { Backdrop(hue: .night) }.widgetURL(URL(string: "cadans://scan"))
        }
        .configurationDisplayName("WidgetScanTitle")
        .description("WidgetScanBody")
        .supportedFamilies([.accessoryCircular, .accessoryRectangular, .accessoryInline, .systemSmall])
    }
}

private struct StillEntry: TimelineEntry { let date: Date }

/// For a widget that always looks the same.
private struct StillProvider: TimelineProvider {
    func placeholder(in context: Context) -> StillEntry { StillEntry(date: .now) }
    func getSnapshot(in context: Context, completion: @escaping (StillEntry) -> Void) { completion(StillEntry(date: .now)) }
    func getTimeline(in context: Context, completion: @escaping (Timeline<StillEntry>) -> Void) { completion(Timeline(entries: [StillEntry(date: .now)], policy: .never)) }
}

private struct ScanWidgetView: View {
    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var scheme
    private let symbol = "barcode.viewfinder"

    var body: some View {
        let ground = Hue.night.ground(evening: scheme == .dark)
        switch family {
        case .accessoryInline: Label("WidgetScanTitle", systemImage: symbol)
        case .accessoryCircular:
            ZStack {
                AccessoryWidgetBackground()
                Image(systemName: symbol).font(.system(size: 28, weight: .semibold)).widgetAccentable()
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("WidgetScanTitle")
        case .accessoryRectangular:
            HStack(spacing: 10) {
                Image(systemName: symbol).font(.system(size: 30, weight: .semibold)).widgetAccentable()
                Text("WidgetScanTitle").font(.headline).lineLimit(2).minimumScaleFactor(0.8)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .combine)
        default:
            VStack(alignment: .leading, spacing: 0) {
                Image(systemName: symbol).font(.system(size: 46, weight: .bold)).foregroundStyle(ground.pop).widgetAccentable().accessibilityHidden(true)
                Spacer(minLength: 8)
                Text("WidgetScanTitle").look(.title).lineLimit(2).minimumScaleFactor(0.7)
            }
            .foregroundStyle(ground.ink)
            .dynamicTypeSize(...DynamicTypeSize.xLarge)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

// MARK: Training

struct TrainingWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "training", provider: SnapshotProvider()) { entry in
            TrainingWidgetView(entry: entry).containerBackground(for: .widget) { Backdrop(hue: .training) }.widgetURL(URL(string: "cadans://training"))
        }
        .configurationDisplayName("WidgetTrainingTitle")
        .description("WidgetTrainingBody")
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryRectangular])
    }
}

private struct TrainingWidgetView: View {
    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var scheme
    let entry: SnapshotEntry

    var body: some View {
        let ground = Hue.training.ground(evening: scheme == .dark)
        let small = family == .accessoryRectangular
        if let training = entry.snapshot?.training {
            let days = Calendar.current.dateComponents([.day], from: Calendar.current.startOfDay(for: training.weekStart), to: entry.date).day ?? 0
            let minutes = days < 7 ? training.minutes : Array(repeating: 0, count: 7)
            VStack(alignment: .leading, spacing: 4) {
                if small {
                    Label(training.title, systemImage: "dumbbell.fill").font(.headline).lineLimit(1).widgetAccentable()
                    Text(training.name).lineLimit(2).minimumScaleFactor(0.8)
                } else {
                    Text(training.title).look(.tiny).foregroundStyle(ground.quiet).lineLimit(1).minimumScaleFactor(0.7)
                    Text(training.name).look(.title).lineLimit(2).minimumScaleFactor(0.7)
                    Spacer(minLength: 4)
                    Rhythm(minutes: minutes, letters: training.letters, today: days % 7, ground: ground)
                }
            }
            .foregroundStyle(small ? .primary : ground.ink)
            .dynamicTypeSize(...DynamicTypeSize.xLarge)
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("\(training.title): \(training.name). \(days < 7 ? training.spoken : "")")
        } else { OpenApp(ink: small ? .primary : ground.ink) }
    }
}

private struct Rhythm: View {
    let minutes: [Double]
    let letters: [String]
    let today: Int
    let ground: Ground

    var body: some View {
        let top = max(minutes.max() ?? 0, 45)
        HStack(alignment: .bottom, spacing: 5) {
            ForEach(Array(zip(minutes, letters).enumerated()), id: \.offset) { index, day in
                VStack(spacing: 4) {
                    Capsule().fill(day.0 > 0 ? (index == today ? ground.pop : ground.mark) : ground.panel).frame(maxWidth: 18).frame(height: day.0 > 0 ? 16 + 30 * day.0 / top : 12).widgetAccentable(day.0 > 0)
                    Text(day.1).font(.custom((index == today ? Look.Weight.heavy : .medium).rawValue, fixedSize: 11)).foregroundStyle(index == today ? ground.ink : ground.quiet)
                }
                .frame(maxWidth: .infinity)
            }
        }
    }
}
