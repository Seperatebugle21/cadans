import CadansCore
import Foundation
#if canImport(FoundationModels)
import FoundationModels
#endif

/// The language model that Apple puts on newer iPhones. It is free, works offline and nothing leaves the phone.
///
/// It only gets the questions that the fixed rules do not know, never one about pain, illness or eating disorders,
/// because the rules answer those first. What it writes is always marked as its own words.
enum PhoneModel {
    #if DEBUG
    /// The simulators of the build have no model. Tests put a fixed text in its place, to check what is around it.
    nonisolated(unsafe) static var stand: String?
    /// Some simulators say that they have a model and then never answer.
    nonisolated(unsafe) static var off = false
    #endif

    static func isReady(_ locale: Locale) -> Bool {
        #if DEBUG
        if stand != nil { return true }
        if off { return false }
        #endif
        #if canImport(FoundationModels)
        if #available(iOS 26.0, *) {
            let model = SystemLanguageModel.default
            return model.isAvailable && model.supportsLocale(locale)
        }
        #endif
        return false
    }

    /// Nil when it refuses, fails or takes too long. Then the fixed answer is shown.
    static func answer(_ question: String, facts: String, locale: Locale) async -> String? {
        #if DEBUG
        if let stand { return stand }
        #endif
        #if canImport(FoundationModels)
        if #available(iOS 26.0, *) {
            return await withTaskGroup(of: String?.self) { group in
                group.addTask {
                    let session = LanguageModelSession(instructions: rules(facts, locale))
                    return try? await session.respond(to: question).content.trimmed.nonEmpty
                }
                group.addTask {
                    try? await Task.sleep(for: .seconds(30))
                    return nil
                }
                let first = await group.next() ?? nil
                group.cancelAll()
                return first
            }
        }
        #endif
        return nil
    }

    /// Reads a wish for a challenge that the fixed rules do not know. What it fills in goes through the same limits, and
    /// the person checks it before anything starts.
    static func wish(_ sentence: String, locale: Locale) async -> Wish? {
        #if DEBUG
        if stand != nil { return Wish(measure: .done, what: sentence, goal: 1, period: .day, periods: 30, step: 0, every: 1, top: nil, mode: .each) }
        #endif
        #if canImport(FoundationModels)
        if #available(iOS 26.0, *) {
            return await withTaskGroup(of: Wish?.self) { group in
                group.addTask {
                    let session = LanguageModelSession(instructions: """
                    You fill in a form for a fitness challenge from one sentence. Only use what the sentence says.
                    The person's locale is \(locale.identifier). Keep the name of the exercise or habit in the language of the sentence.
                    """)
                    return try? await session.respond(to: sentence, generating: Plan.self).content.wish
                }
                group.addTask {
                    // Somebody waits for a form that they can also fill in themselves.
                    try? await Task.sleep(for: .seconds(10))
                    return nil
                }
                let first = await group.next() ?? nil
                group.cancelAll()
                return first
            }
        }
        #endif
        return nil
    }

    static func rules(_ facts: String, _ locale: Locale) -> String {
        let code = locale.language.languageCode?.identifier ?? "en"
        let language = Locale(identifier: "en").localizedString(forLanguageCode: code) ?? "English"
        return """
        You are the coach in a fitness app. The person's locale is \(locale.identifier). You MUST respond in \(language).
        Answer the question in at most four short, plain sentences, without lists or markup. Speak informally.
        Use only the numbers under FACTS and never invent a number. Say so when you do not know something.
        Only talk about training, food, sleep, recovery and motivation. Politely decline everything else.
        Never give a diagnosis or advice about medicines, pain or illness: tell the person to ask a doctor.
        Never advise eating less than the goal, skipping meals, or training through pain or fever.

        FACTS
        \(facts)
        """
    }
}

#if canImport(FoundationModels)
/// The form that the model fills in.
@available(iOS 26.0, *)
@Generable
private struct Plan {
    @Guide(description: "What is counted: repetitions of one exercise, seconds that a position is held, steps, minutes of movement, workouts, or a habit that is done or not", .anyOf(["repetitions", "seconds", "steps", "minutes", "workouts", "habit"]))
    var kind: String
    @Guide(description: "The exercise or the habit in at most five words")
    var what: String
    @Guide(description: "The goal for one day, week or month. 0 when the sentence has no number for it")
    var goal: Int
    @Guide(description: "Whether the goal is for a day, a week or a month", .anyOf(["day", "week", "month"]))
    var period: String
    @Guide(description: "For how many of these days, weeks or months. 0 when the sentence does not say it")
    var length: Int
    @Guide(description: "How much the goal goes up each time. 0 when it stays the same")
    var more: Int
    @Guide(description: "After how many days, weeks or months the goal goes up again. 1 for every time")
    var every: Int

    var wish: Wish {
        let measures: [String: Measure] = ["repetitions": .reps, "seconds": .seconds, "steps": .steps, "minutes": .minutes, "workouts": .workouts]
        let periods: [String: Period] = ["week": .week, "month": .month]
        func small(_ value: Int) -> Int32 { Int32(min(max(value, 0), 1_000_000)) }
        return Wish(measure: measures[kind] ?? .done, what: what, goal: small(goal), period: periods[period] ?? .day, periods: small(length), step: small(more), every: small(every), top: nil, mode: .each)
    }
}
#endif
