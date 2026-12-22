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
    #endif

    static func isReady(_ locale: Locale) -> Bool {
        #if DEBUG
        if stand != nil { return true }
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
