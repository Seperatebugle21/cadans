import CadansCore
import SwiftUI

/// What was recorded over a month, a quarter, a year or everything, next to the period before.
struct ReportScreen: View {
    private struct Choice: Equatable {
        var period = ReportPeriod.month
        var back = 0
    }

    @Environment(AppModel.self) private var app
    @State private var choice = Choice()
    @State private var report: Report?
    @State private var file: TextFile?
    @State private var saving = false
    @State private var message: String?

    var body: some View {
        let t = app.t
        Page(title: t[.reportTitle]) {
            Picker(t[.reportTitle], selection: Binding { choice.period } set: { choice = Choice(period: $0) }) {
                ForEach(ReportPeriod.entries, id: \.self) { Text(name($0)).tag($0) }
            }
            .pickerStyle(.segmented).labelsHidden().padding(.vertical, 10).listRowSeparator(.hidden)
            if let report {
                steps(report).listRowSeparator(.hidden)
                if report.empty { EmptyNote(text: t[.reportEmpty]) } else { content(report) }
            }
        }
        .toolbar {
            if let report, !report.empty { ShareLink(item: t.reportText(report: report)) { Label(t[.share], systemImage: "square.and.arrow.up") } }
        }
        .reads($report, key: choice) { $0.reports.report(period: choice.period, back: Int32(choice.back)) }
        .fileExporter(isPresented: $saving, document: file, contentType: .commaSeparatedText, defaultFilename: "cadans-\(report?.from.iso ?? "")") { result in
            if case .success = result { message = t[.saved] } else { message = t[.saveFailed] }
            file = nil
        }
    }

    private func name(_ period: ReportPeriod) -> String {
        switch period {
        case .month: app.t[.month]
        case .quarter: app.t[.quarter]
        case .year: app.t[.year]
        default: app.t[.allTime]
        }
    }

    @ViewBuilder
    private func steps(_ report: Report) -> some View {
        let t = app.t
        VStack(spacing: 4) {
            if report.period != .everything {
                HStack {
                    IconButton(symbol: "chevron.backward", label: t[.periodBefore]) { choice.back += 1 }
                    Text(t.reportTitle(period: report.period, from: report.from)).font(.headline).frame(maxWidth: .infinity, minHeight: 44)
                    IconButton(symbol: "chevron.forward", label: t[.periodAfter], tint: choice.back == 0 ? Palette.rule : Palette.accent) { choice.back -= 1 }.disabled(choice.back == 0)
                }
            }
            if let from = report.comparedFrom, let to = report.comparedTo, report.figures.contains(where: { $0.before != nil }) {
                Quiet(t.with(key: .reportCompared, first: t.dateLong(day: from), second: t.dateLong(day: to))).frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }

    @ViewBuilder
    private func content(_ report: Report) -> some View {
        let t = app.t
        if report.bars.count > 1, report.bars.contains(where: { $0.minutes > 0 }) { bars(report).padding(.vertical, 8).listRowSeparator(.hidden) }
        ForEach(ReportGroup.entries, id: \.self) { group in
            let figures = report.figures(group: group)
            if !figures.isEmpty {
                Heading(title: t.name(value: group)).padding(.top, 14).listRowSeparator(.hidden)
                ForEach(figures, id: \.kind) { figure in
                    Line(label: t.name(value: figure.kind), value: t.figure(kind: figure.kind, value: figure.value), note: figure.before.map { t.with(key: .reportBefore, first: t.figure(kind: figure.kind, value: $0.doubleValue)) })
                }
            }
        }
        if !report.strength.isEmpty {
            Heading(title: t[.reportStrength]).padding(.top, 14).listRowSeparator(.hidden)
            ForEach(report.strength, id: \.name) { Line(label: $0.name, value: t.strengthChange(change: $0)) }
        }
        if let message { Text(message).foregroundStyle(Palette.accent) }
        Button(t[.saveSpreadsheet]) {
            file = TextFile(text: app.core.reports.spreadsheet(report: report))
            saving = true
        }
        .buttonStyle(.bordered).padding(.vertical, 14).listRowSeparator(.hidden)
    }

    private func bars(_ report: Report) -> some View {
        let t = app.t
        let points = report.bars.enumerated().map { index, bar in
            Point(x: Double(index), label: report.barsAreWeeks ? t.date(day: bar.start) : t.reportTitle(period: .month, from: bar.start), value: bar.minutes)
        }
        return VStack(alignment: .leading, spacing: 8) {
            Quiet(t[report.barsAreWeeks ? .reportPerWeek : .reportPerMonth])
            SeriesChart(title: t[report.barsAreWeeks ? .reportPerWeek : .reportPerMonth], points: points, color: Palette.move, format: { t.duration(minutes: Int32($0.rounded())) }, bars: true)
        }
    }
}
