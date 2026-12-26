import AppIntents
import CadansCore

/// What Coach answers when somebody asks through Siri, Spotlight or the Shortcuts app. The rules of the coach give the
/// answer on the phone itself, and Siri reads it aloud. "Coach" counts as a name of the app too (INAlternativeAppNames).
///
/// The build reads the intents and the sentences below without running them. So every intent stands here in full and every
/// sentence is written out. They come from `i18n/siri.psv`, and `tools/build_siri.py` puts them here and their translations in
/// `AppShortcuts.strings`. `VoiceTest` checks that none is missing and that Coach itself understands each one in the same way.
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

/// The questions that share the last shortcut, because iOS allows only ten of those. Siri knows each of them by its title and by the other ways to say it.
enum CoachQuestion: String, AppEnum {
    // Questions, by build_siri.py
    case breakfast
    case lunch
    case dinner
    case snack
    case protein
    case water
    case fiber
    case calories
    case menu
    case weight
    case steps
    case challenges
    case restDays
    case restBetween
    case howHeavy
    case sets
    case cardio
    case warmUp
    case stalled
    case loseFat
    case buildMuscle
    case shortTime
    case motivation
    case together
    case soreness
    case sick
    case injury
    case overeaten
    case supplements
    case coffee
    case alcohol
    case aroundTraining
    case lateEating
    case lateTraining
    case heat
    case chest
    case back
    case legs
    case shoulders
    case arms
    case abs
    case skills

    static let typeDisplayRepresentation: TypeDisplayRepresentation = "SiriQuestionPart"
    static let caseDisplayRepresentations: [CoachQuestion: DisplayRepresentation] = [
        .breakfast: DisplayRepresentation(title: "SiriAskBreakfast", synonyms: ["SiriAskBreakfast2", "SiriAskBreakfast3"]),
        .lunch: DisplayRepresentation(title: "SiriAskLunch", synonyms: ["SiriAskLunch2", "SiriAskLunch3"]),
        .dinner: DisplayRepresentation(title: "SiriAskDinner", synonyms: ["SiriAskDinner2", "SiriAskDinner3", "SiriAskDinner4"]),
        .snack: DisplayRepresentation(title: "SiriAskSnack", synonyms: ["SiriAskSnack2", "SiriAskSnack3"]),
        .protein: DisplayRepresentation(title: "SiriAskProtein", synonyms: ["SiriAskProtein2", "SiriAskProtein3", "SiriAskProtein4"]),
        .water: DisplayRepresentation(title: "SiriAskWater", synonyms: ["SiriAskWater2", "SiriAskWater3", "SiriAskWater4"]),
        .fiber: DisplayRepresentation(title: "SiriAskFiber", synonyms: ["SiriAskFiber2"]),
        .calories: DisplayRepresentation(title: "SiriAskCalories", synonyms: ["SiriAskCalories2", "SiriAskCalories3"]),
        .menu: DisplayRepresentation(title: "SiriAskMenu", synonyms: ["SiriAskMenu2", "SiriAskMenu3", "SiriAskMenu4"]),
        .weight: DisplayRepresentation(title: "SiriAskWeight", synonyms: ["SiriAskWeight2", "SiriAskWeight3", "SiriAskWeight4"]),
        .steps: DisplayRepresentation(title: "SiriAskSteps", synonyms: ["SiriAskSteps2", "SiriAskSteps3"]),
        .challenges: DisplayRepresentation(title: "SiriAskChallenges", synonyms: ["SiriAskChallenges2", "SiriAskChallenges3", "SiriAskChallenges4"]),
        .restDays: DisplayRepresentation(title: "SiriAskRestDays", synonyms: ["SiriAskRestDays2", "SiriAskRestDays3"]),
        .restBetween: DisplayRepresentation(title: "SiriAskRestBetween", synonyms: ["SiriAskRestBetween2"]),
        .howHeavy: DisplayRepresentation(title: "SiriAskHowHeavy", synonyms: ["SiriAskHowHeavy2", "SiriAskHowHeavy3"]),
        .sets: DisplayRepresentation(title: "SiriAskSets", synonyms: ["SiriAskSets2"]),
        .cardio: DisplayRepresentation(title: "SiriAskCardio", synonyms: ["SiriAskCardio2", "SiriAskCardio3"]),
        .warmUp: DisplayRepresentation(title: "SiriAskWarmUp", synonyms: ["SiriAskWarmUp2"]),
        .stalled: DisplayRepresentation(title: "SiriAskStalled", synonyms: ["SiriAskStalled2", "SiriAskStalled3"]),
        .loseFat: DisplayRepresentation(title: "SiriAskLoseFat", synonyms: ["SiriAskLoseFat2", "SiriAskLoseFat3"]),
        .buildMuscle: DisplayRepresentation(title: "SiriAskBuildMuscle", synonyms: ["SiriAskBuildMuscle2", "SiriAskBuildMuscle3"]),
        .shortTime: DisplayRepresentation(title: "SiriAskShortTime", synonyms: ["SiriAskShortTime2", "SiriAskShortTime3"]),
        .motivation: DisplayRepresentation(title: "SiriAskMotivation", synonyms: ["SiriAskMotivation2", "SiriAskMotivation3"]),
        .together: DisplayRepresentation(title: "SiriAskTogether", synonyms: ["SiriAskTogether2", "SiriAskTogether3"]),
        .soreness: DisplayRepresentation(title: "SiriAskSoreness", synonyms: ["SiriAskSoreness2"]),
        .sick: DisplayRepresentation(title: "SiriAskSick", synonyms: ["SiriAskSick2"]),
        .injury: DisplayRepresentation(title: "SiriAskInjury", synonyms: ["SiriAskInjury2"]),
        .overeaten: DisplayRepresentation(title: "SiriAskOvereaten", synonyms: ["SiriAskOvereaten2"]),
        .supplements: DisplayRepresentation(title: "SiriAskSupplements", synonyms: ["SiriAskSupplements2", "SiriAskSupplements3"]),
        .coffee: DisplayRepresentation(title: "SiriAskCoffee", synonyms: ["SiriAskCoffee2"]),
        .alcohol: DisplayRepresentation(title: "SiriAskAlcohol", synonyms: ["SiriAskAlcohol2"]),
        .aroundTraining: DisplayRepresentation(title: "SiriAskAroundTraining", synonyms: ["SiriAskAroundTraining2"]),
        .lateEating: DisplayRepresentation(title: "SiriAskLateEating", synonyms: ["SiriAskLateEating2"]),
        .lateTraining: DisplayRepresentation(title: "SiriAskLateTraining", synonyms: ["SiriAskLateTraining2"]),
        .heat: DisplayRepresentation(title: "SiriAskHeat", synonyms: ["SiriAskHeat2"]),
        .chest: DisplayRepresentation(title: "SiriAskChest", synonyms: ["SiriAskChest2"]),
        .back: DisplayRepresentation(title: "SiriAskBack", synonyms: ["SiriAskBack2"]),
        .legs: DisplayRepresentation(title: "SiriAskLegs", synonyms: ["SiriAskLegs2"]),
        .shoulders: DisplayRepresentation(title: "SiriAskShoulders", synonyms: ["SiriAskShoulders2"]),
        .arms: DisplayRepresentation(title: "SiriAskArms", synonyms: ["SiriAskArms2"]),
        .abs: DisplayRepresentation(title: "SiriAskAbs", synonyms: ["SiriAskAbs2"]),
        .skills: DisplayRepresentation(title: "SiriAskSkills", synonyms: ["SiriAskSkills2"]),
    ]
    // End

    /// Coach understands its own titles, in the language of the phone too.
    var asked: String { Self.caseDisplayRepresentations[self].map { String(localized: $0.title) } ?? rawValue }
}

struct AskAboutIntent: AppIntent {
    static let title: LocalizedStringResource = "SiriAskAbout"
    static let authenticationPolicy: IntentAuthenticationPolicy = .requiresAuthentication

    @Parameter(title: "SiriQuestionPart")
    var subject: CoachQuestion

    func perform() async throws -> some IntentResult & ProvidesDialog {
        let asked = subject.asked
        return await .result(dialog: Aloud.dialog { $0.say(typed: asked) })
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
                "\(.applicationName) how does my day look",
                "\(.applicationName) what is the plan for today",
                "\(.applicationName) what do I have to do today",
                "\(.applicationName) what do I have today",
                "\(.applicationName) what is on my schedule today",
                "\(.applicationName) give me my day",
                "\(.applicationName) tell me about my day",
                "\(.applicationName) go over my day",
                "\(.applicationName) my plan for today",
                "\(.applicationName) overview of today",
                "Good morning \(.applicationName)",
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
                "\(.applicationName) do I have to train today",
                "\(.applicationName) do I train today",
                "\(.applicationName) can I work out today",
                "\(.applicationName) should I go to the gym today",
                "\(.applicationName) should I go to the gym",
                "\(.applicationName) is today a good day to train",
                "\(.applicationName) am I ready to train",
                "\(.applicationName) should I rest today",
                "\(.applicationName) is today a rest day",
                "\(.applicationName) can I skip today",
                "\(.applicationName) is it smart to train today",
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
                "\(.applicationName) what is my workout today",
                "\(.applicationName) what is my next workout",
                "\(.applicationName) what do I train today",
                "\(.applicationName) which muscles should I train today",
                "\(.applicationName) which exercises should I do today",
                "\(.applicationName) which workout is on my schedule",
                "\(.applicationName) which routine is it today",
                "\(.applicationName) what should I do at the gym",
                "\(.applicationName) which muscle is behind",
                "\(.applicationName) give me my workout",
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
                "\(.applicationName) what can I eat",
                "\(.applicationName) what can I eat now",
                "\(.applicationName) what should I eat",
                "\(.applicationName) what else can I eat today",
                "\(.applicationName) how much can I still eat",
                "\(.applicationName) how many calories can I still have",
                "\(.applicationName) how many calories are left",
                "\(.applicationName) I am hungry",
                "\(.applicationName) I am hungry what can I eat",
                "\(.applicationName) give me something to eat",
                "\(.applicationName) give me a recipe",
                "\(.applicationName) what fits in my day",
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
                "\(.applicationName) what do I still have to do today",
                "\(.applicationName) what do I still need today",
                "\(.applicationName) how are my goals",
                "\(.applicationName) what are my goals for today",
                "\(.applicationName) did I reach my goals today",
                "\(.applicationName) am I done for today",
                "\(.applicationName) did I do enough today",
                "\(.applicationName) am I on track today",
                "\(.applicationName) have I eaten enough",
                "\(.applicationName) what did I eat today",
                "\(.applicationName) how much did I eat today",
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
                "\(.applicationName) how was my night",
                "\(.applicationName) how did I sleep last night",
                "\(.applicationName) did I sleep well",
                "\(.applicationName) did I sleep enough",
                "\(.applicationName) how much did I sleep",
                "\(.applicationName) how many hours did I sleep",
                "\(.applicationName) how am I sleeping lately",
                "\(.applicationName) what do you think of my sleep",
                "\(.applicationName) tell me about my sleep",
                "\(.applicationName) how do I sleep better",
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
                "\(.applicationName) how is my recovery today",
                "\(.applicationName) how recovered am I",
                "\(.applicationName) how rested am I",
                "\(.applicationName) am I well rested",
                "\(.applicationName) did I recover enough",
                "\(.applicationName) how is my body doing",
                "\(.applicationName) is my body recovered",
                "\(.applicationName) what is my recovery",
                "\(.applicationName) tell me about my recovery",
                "\(.applicationName) why am I so tired",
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
                "\(.applicationName) how was my week",
                "\(.applicationName) how is this week going",
                "\(.applicationName) how is it going",
                "\(.applicationName) how am I doing this week",
                "\(.applicationName) am I doing well",
                "\(.applicationName) am I making progress",
                "\(.applicationName) give me my week",
                "\(.applicationName) go over my week",
                "\(.applicationName) analyse my week",
                "\(.applicationName) overview of my week",
                "\(.applicationName) what do you think of my week",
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
                "\(.applicationName) can I ask you something",
                "\(.applicationName) I want to ask something",
                "\(.applicationName) help me",
                "\(.applicationName) another question",
                "Hey \(.applicationName)",
                "I want to talk to \(.applicationName)",
                "I want to ask \(.applicationName) something",
            ],
            shortTitle: "SiriQuestion", systemImageName: "bubble.left.fill"
        )
        AppShortcut(
            intent: AskAboutIntent(),
            phrases: [
                "\(.applicationName) \(\.$subject)",
            ],
            shortTitle: "SiriAskAbout", systemImageName: "questionmark.bubble.fill"
        )
    }
}
