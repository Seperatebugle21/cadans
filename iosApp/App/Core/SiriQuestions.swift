import AppIntents
import CadansCore

/// What Coach answers when somebody asks through Siri, Spotlight or the Shortcuts app. The rules of the coach give the
/// answer on the phone itself, and Siri reads it aloud. "Coach" counts as a name of the app too (INAlternativeAppNames).
///
/// The build reads the intents and the sentences below without running them. So every intent stands here in full, every
/// sentence is written out, and `AppShortcuts.strings` holds each of them in the four languages. `VoiceTest` checks that
/// none is missing and that Coach itself understands each one in the same way.
enum Aloud {
    @MainActor
    static func dialog(_ topic: Topic) async -> IntentDialog { await dialog { $0.say(topic: topic) } }

    @MainActor
    static func dialog(_ ask: (CoachTalk) -> String) async -> IntentDialog {
        let app = await AppModel.opened.value
        // Without this the last night is missing for whoever did not open the app yet.
        await app.refreshHealth(within: 4)
        return IntentDialog(stringLiteral: answer(app, ask))
    }

    /// Every intent asks for the owner of the phone first (`requiresAuthentication`), and that is whom the lock of the app asks for too.
    /// So the lock keeps Siri silent only for whoever chose that.
    @MainActor
    static func answer(_ app: AppModel, _ ask: (CoachTalk) -> String) -> String {
        if !app.hasProfile { return app.t[.aloudSetup] }
        return app.lock.silencesSiri ? app.t[.aloudLocked] : ask(app.core.talk)
    }
}

struct TodayIntent: AppIntent {
    static let title: LocalizedStringResource = "SiriToday"
    static let authenticationPolicy: IntentAuthenticationPolicy = .requiresAuthentication

    func perform() async throws -> some IntentResult & ProvidesDialog { await .result(dialog: Aloud.dialog(.today)) }
}

struct TrainNowIntent: AppIntent {
    static let title: LocalizedStringResource = "SiriTrainNow"
    static let authenticationPolicy: IntentAuthenticationPolicy = .requiresAuthentication

    func perform() async throws -> some IntentResult & ProvidesDialog { await .result(dialog: Aloud.dialog(.trainnow)) }
}

struct WhatTrainIntent: AppIntent {
    static let title: LocalizedStringResource = "SiriWhatTrain"
    static let authenticationPolicy: IntentAuthenticationPolicy = .requiresAuthentication

    func perform() async throws -> some IntentResult & ProvidesDialog { await .result(dialog: Aloud.dialog(.whattrain)) }
}

struct EatIntent: AppIntent {
    static let title: LocalizedStringResource = "SiriEat"
    static let authenticationPolicy: IntentAuthenticationPolicy = .requiresAuthentication

    func perform() async throws -> some IntentResult & ProvidesDialog { await .result(dialog: Aloud.dialog(.eat)) }
}

struct GoalsIntent: AppIntent {
    static let title: LocalizedStringResource = "SiriGoals"
    static let authenticationPolicy: IntentAuthenticationPolicy = .requiresAuthentication

    func perform() async throws -> some IntentResult & ProvidesDialog { await .result(dialog: Aloud.dialog(.goals)) }
}

struct SleepIntent: AppIntent {
    static let title: LocalizedStringResource = "SiriSleep"
    static let authenticationPolicy: IntentAuthenticationPolicy = .requiresAuthentication

    func perform() async throws -> some IntentResult & ProvidesDialog { await .result(dialog: Aloud.dialog(.sleep)) }
}

struct RecoveryIntent: AppIntent {
    static let title: LocalizedStringResource = "SiriRecovery"
    static let authenticationPolicy: IntentAuthenticationPolicy = .requiresAuthentication

    func perform() async throws -> some IntentResult & ProvidesDialog { await .result(dialog: Aloud.dialog(.recovery)) }
}

struct WeekIntent: AppIntent {
    static let title: LocalizedStringResource = "SiriWeek"
    static let authenticationPolicy: IntentAuthenticationPolicy = .requiresAuthentication

    func perform() async throws -> some IntentResult & ProvidesDialog { await .result(dialog: Aloud.dialog(.week)) }
}

/// Everything else. Siri asks for the question first, because a sentence for Siri cannot hold words that nobody knows beforehand.
struct QuestionIntent: AppIntent {
    static let title: LocalizedStringResource = "SiriQuestion"
    static let authenticationPolicy: IntentAuthenticationPolicy = .requiresAuthentication

    @Parameter(title: "SiriQuestionPart", requestValueDialog: "SiriQuestionAsk")
    var question: String

    func perform() async throws -> some IntentResult & ProvidesDialog {
        let question = question
        return await .result(dialog: Aloud.dialog { $0.say(typed: question) })
    }
}

/// iOS allows ten of these, and puts them in Siri as soon as the app is installed.
struct CoachShortcuts: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(
            intent: TodayIntent(),
            phrases: [
                "\(.applicationName) what does my day look like",
                "What does my day look like \(.applicationName)",
                "Ask \(.applicationName) what my day looks like",
                "\(.applicationName) what should I do today",
                "\(.applicationName) what is planned today",
            ],
            shortTitle: "SiriToday", systemImageName: "calendar"
        )
        AppShortcut(
            intent: TrainNowIntent(),
            phrases: [
                "\(.applicationName) should I train today",
                "Should I train today \(.applicationName)",
                "Ask \(.applicationName) if I should train today",
                "\(.applicationName) should I work out today",
                "\(.applicationName) can I train today",
            ],
            shortTitle: "SiriTrainNow", systemImageName: "figure.strengthtraining.traditional"
        )
        AppShortcut(
            intent: WhatTrainIntent(),
            phrases: [
                "\(.applicationName) which workout should I do today",
                "Which workout should I do today \(.applicationName)",
                "Ask \(.applicationName) which workout I do today",
                "\(.applicationName) what should I train today",
                "\(.applicationName) which workout is next",
            ],
            shortTitle: "SiriWhatTrain", systemImageName: "dumbbell.fill"
        )
        AppShortcut(
            intent: EatIntent(),
            phrases: [
                "\(.applicationName) what can I still eat",
                "What can I still eat \(.applicationName)",
                "Ask \(.applicationName) what I can still eat",
                "\(.applicationName) how many calories do I have left",
                "\(.applicationName) what should I eat tonight",
            ],
            shortTitle: "SiriEat", systemImageName: "fork.knife"
        )
        AppShortcut(
            intent: GoalsIntent(),
            phrases: [
                "\(.applicationName) what is still open today",
                "What is still open today \(.applicationName)",
                "Ask \(.applicationName) what is still open today",
                "\(.applicationName) did I reach my goals",
                "\(.applicationName) what is left to do",
            ],
            shortTitle: "SiriGoals", systemImageName: "checklist"
        )
        AppShortcut(
            intent: SleepIntent(),
            phrases: [
                "\(.applicationName) how did I sleep",
                "How did I sleep \(.applicationName)",
                "Ask \(.applicationName) how I slept",
                "\(.applicationName) how long did I sleep",
                "\(.applicationName) how was my sleep",
            ],
            shortTitle: "SiriSleep", systemImageName: "moon.fill"
        )
        AppShortcut(
            intent: RecoveryIntent(),
            phrases: [
                "\(.applicationName) how is my recovery",
                "How is my recovery \(.applicationName)",
                "Ask \(.applicationName) how my recovery is",
                "\(.applicationName) am I recovered",
                "\(.applicationName) what does my recovery say",
            ],
            shortTitle: "SiriRecovery", systemImageName: "bolt.heart.fill"
        )
        AppShortcut(
            intent: WeekIntent(),
            phrases: [
                "\(.applicationName) how is my week going",
                "How is my week going \(.applicationName)",
                "Ask \(.applicationName) how my week is going",
                "\(.applicationName) how am I doing",
                "\(.applicationName) how was this week",
            ],
            shortTitle: "SiriWeek", systemImageName: "chart.bar.fill"
        )
        AppShortcut(
            intent: QuestionIntent(),
            phrases: [
                "Ask \(.applicationName)",
                "Ask \(.applicationName) something",
                "\(.applicationName) I have a question",
                "I have a question for \(.applicationName)",
                "Talk to \(.applicationName)",
            ],
            shortTitle: "SiriQuestion", systemImageName: "bubble.left.fill"
        )
    }
}
