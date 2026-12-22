import CadansCore
import SwiftUI

/// Adds something to one meal: from the search, the scanner, a recipe, a saved meal or only the numbers.
struct AddFood: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let day: Day
    let meal: Meal
    @State private var quick = false
    @State private var ideas: [MealIdea]?

    var body: some View {
        let t = app.t
        NavigationStack {
            FoodSearch(title: t.name(value: meal), action: t[.add], ideas: fitting) { food, grams in
                _ = app.core.nutrition.log(food: food, grams: grams, meal: meal, day: day)
                done()
            } extra: { choose in
                let meals = app.core.nutrition.savedMeals()
                let recipes = app.core.nutrition.recipes()
                if !meals.isEmpty {
                    Section(t[.savedMeals]) {
                        ForEach(meals, id: \.id) { saved in
                            Button {
                                app.core.nutrition.logMeal(saved: saved, meal: meal, day: day)
                                done()
                            } label: { Entry(title: saved.name, note: saved.items.map(\.food.name).joined(separator: ", ")) }.buttonStyle(.plain)
                        }
                    }
                }
                if !recipes.isEmpty {
                    Section(t[.recipes]) {
                        ForEach(recipes, id: \.id) { recipe in
                            Button { choose(NutritionMath.shared.asFood(recipe: recipe)) } label: { Entry(title: recipe.name) }.buttonStyle(.plain)
                        }
                    }
                }
                Button(t[.quickAdd], systemImage: "bolt") { quick = true }
            }
        }
        .reads($ideas) { $0.mealIdeas(day: day, meal: meal) }
        .sheet(isPresented: $quick) {
            FoodForm(title: t[.quickAdd], barcode: nil, full: false) { made in
                _ = app.core.nutrition.quickAdd(name: made.name.nonEmpty ?? t[.quickAdd], amounts: made.amounts, meal: meal, day: day)
                done()
            }
        }
    }

    private var fitting: Fitting? {
        guard let ideas, !ideas.isEmpty else { return nil }
        return Fitting(title: app.t[day.isAfter(app.core.today) ? .mealIdeasPlan : .mealIdeas], ideas: ideas) { idea in
            app.core.nutrition.logIdea(idea: idea, meal: meal, day: day)
            done()
        }
    }

    private func done() {
        UINotificationFeedbackGenerator().notificationOccurred(.success)
        dismiss()
    }
}

/// Meals that fit what is left of the day.
struct Fitting {
    let title: String
    let ideas: [MealIdea]
    let onPick: (MealIdea) -> Void
}

/// Search, scan or create a food and choose the amount. Used for meals and for recipes.
struct FoodSearch<Extra: View>: View {
    private struct Chosen: Identifiable {
        let food: Food
        var grams: Double?
        var id: String { food.code }
    }

    private enum Way: Identifiable {
        case scan, unknown(String), create(String?)
        var id: String {
            switch self {
            case .scan: "scan"
            case let .unknown(code): "unknown\(code)"
            case let .create(code): "create\(code ?? "")"
            }
        }
    }

    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let title: String
    let action: String
    var ideas: Fitting?
    let onPick: (Food, Double) -> Void
    @ViewBuilder let extra: (@escaping (Food) -> Void) -> Extra

    @State private var text = ""
    @State private var recent: [FoodLog]?
    @State private var found: [Food]?
    @State private var chosen: Chosen?
    @State private var way: Way?

    var body: some View {
        let t = app.t
        List {
            Button(t[.scanBarcode], systemImage: "barcode.viewfinder") { way = .scan }
            if text.trimmed.isEmpty {
                if let ideas {
                    Section {
                        ForEach(ideas.ideas, id: \.name) { idea in
                            Button { ideas.onPick(idea) } label: { Entry(title: idea.name, note: t.about(idea: idea)) }.buttonStyle(.plain)
                        }
                    } header: { Text(ideas.title) } footer: { Text(t[.mealIdeasNote]) }
                }
                Section(t[.recentFoods]) {
                    if recent?.isEmpty == true { Quiet(t[.recentEmpty]) }
                    ForEach(recent ?? [], id: \.id) { log in
                        row(log.food, "\(t.number(value: log.grams, decimals: 0)) g") { chosen = Chosen(food: log.food, grams: log.grams) }
                    }
                }
                extra { chosen = Chosen(food: $0) }
            } else if let found {
                if found.isEmpty { Quiet(t.with(key: .searchFoodEmpty, first: text.trimmed)) }
                ForEach(found, id: \.code) { food in row(food, nil) { chosen = Chosen(food: food) } }
            }
            Button(t[.createFood], systemImage: "plus") { way = .create(nil) }
        }
        .navigationTitle(title)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .cancellationAction) { Button(t[.cancel]) { dismiss() } } }
        .searchable(text: $text, placement: .navigationBarDrawer(displayMode: .always), prompt: t[.searchFood])
        .autocorrectionDisabled()
        .reads($recent) { $0.nutrition.recent(max: 25) }
        .reads($found, key: text) { text.trimmed.isEmpty ? [] : $0.nutrition.search(text: text) }
        .sheet(item: $chosen) { choice in
            PortionSheet(food: choice.food, initial: choice.grams ?? choice.food.servingGrams?.doubleValue ?? 100, action: action) {
                onPick(choice.food, $0)
                dismiss()
            }
        }
        .sheet(item: $way) { way in
            switch way {
            case .scan: ScannerSheet(onCode: scanned)
            case let .unknown(code):
                NavigationStack {
                    EmptyNote(title: t[.productUnknown], text: "\(t[.productUnknownBody]) (\(code))", action: t[.createFood]) { self.way = .create(code) }
                        .padding(20).frame(maxHeight: .infinity, alignment: .top)
                        .toolbar { ToolbarItem(placement: .cancellationAction) { Button(t[.close]) { self.way = nil } } }
                }
                .presentationDetents([.medium])
            case let .create(code):
                FoodForm(title: t[.createFood], barcode: code, full: true) { made in
                    chosen = Chosen(food: app.core.nutrition.createFood(name: made.name, brand: made.brand, barcode: made.barcode, per100g: made.amounts, servingGrams: made.serving?.boxed))
                }
            }
        }
    }

    private func row(_ food: Food, _ amount: String?, action: @escaping () -> Void) -> some View {
        let energy = food.per100g[.energy].map { "\(app.t.kcal(value: $0)) / 100 g" }
        return Button(action: action) { Entry(title: food.name, note: [food.brand, amount, energy].compactMap { $0 }.joined(separator: " · ")) }.buttonStyle(.plain)
    }

    private func scanned(_ code: String) {
        way = nil
        let food = app.core.nutrition.byBarcode(code: code)
        // The next sheet can only open once this one has gone.
        Task {
            try? await Task.sleep(for: .milliseconds(450))
            if let food { chosen = Chosen(food: food) } else { way = .unknown(code) }
        }
    }
}

extension FoodSearch where Extra == EmptyView {
    init(title: String, action: String, onPick: @escaping (Food, Double) -> Void) {
        self.init(title: title, action: action, onPick: onPick) { _ in EmptyView() }
    }
}

/// The amount, with what it adds up to while typing.
struct PortionSheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let food: Food
    let initial: Double
    let action: String
    var onDelete: (() -> Void)?
    let onDone: (Double) -> Void
    @State private var text = ""

    private var grams: Double? { app.t.parse(text: text)?.doubleValue.inside(0.1...10_000) }

    var body: some View {
        let t = app.t
        let macros = Nutrient.companion.macros
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(food.name).font(.title3.weight(.semibold)).accessibilityAddTraits(.isHeader)
                    Quiet([food.brand, t.name(value: food.source)].compactMap { $0 }.joined(separator: " · "))
                }
                NumberField(label: t[.amountGrams], text: $text, unit: "g", problem: text.isEmpty || grams != nil ? nil : t[.checkNumber]).font(.title3)
                Flow {
                    if let serving = food.servingGrams?.doubleValue {
                        ForEach([1.0, 2.0], id: \.self) { count in
                            let amount = t.number(value: serving * count, decimals: 1)
                            Button("\(Int(count)) × \(t.serving(label: food.servingLabel)) (\(amount) g)") { text = amount }
                        }
                    }
                    Button("100 g") { text = "100" }
                }
                .buttonStyle(.bordered)
                Flow(spacing: 24) {
                    ForEach(macros, id: \.self) { nutrient in
                        VStack(alignment: .leading) {
                            Text(food.per100g[nutrient].map { t.number(value: $0 * (grams ?? 0) / 100, decimals: 0) } ?? "–").font(.figureSmall)
                            Quiet(nutrient == .energy ? "kcal" : t.name(value: nutrient))
                        }
                        .accessibilityElement(children: .combine)
                    }
                }
                if macros.contains(where: { food.per100g[$0] == nil }) { Quiet(t[.unknownExplained]) }
                Button {
                    guard let grams else { return }
                    dismiss()
                    onDone(grams)
                } label: { Text(action).frame(maxWidth: .infinity) }
                    .filled().controlSize(.large).disabled(grams == nil)
                if let onDelete {
                    Button(t[.delete_], role: .destructive) {
                        dismiss()
                        onDelete()
                    }
                    .foregroundStyle(Palette.danger).frame(maxWidth: .infinity, minHeight: 44)
                }
            }
            .padding(20)
        }
        .scrollDismissesKeyboard(.interactively)
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .onAppear { if text.isEmpty { text = t.number(value: initial, decimals: 1) } }
    }
}

/// What a person typed about a food.
struct TypedFood {
    let name: String
    let brand: String?
    let barcode: String?
    let amounts: Nutrients
    let serving: Double?
}

/// With `full` a food per 100 g for the own list, otherwise only the numbers of one meal.
struct FoodForm: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let title: String
    let barcode: String?
    let full: Bool
    let onSave: (TypedFood) -> Void
    @State private var name = ""
    @State private var brand = ""
    @State private var code = ""
    @State private var serving = ""
    @State private var values: [Nutrient: String] = [:]

    private var fields: [Nutrient] { Nutrient.companion.macros + (full ? [.saturatedfat, .sugar, .fiber, .sodium] : []) }
    private var amounts: [Nutrient: Double] { values.compactMapValues { app.t.parse(text: $0)?.doubleValue } }

    /// Nothing contains more than 100 g of protein, carbs or fat per 100 g, or more energy than pure fat.
    private func wrong(_ nutrient: Nutrient) -> Bool {
        guard full, let amount = amounts[nutrient] else { return false }
        return nutrient == .energy ? amount > 900 : nutrient.unit == "g" && amount > 100
    }

    var body: some View {
        let t = app.t
        let optional = t[.optional]
        let ready = (!name.trimmed.isEmpty || !full) && amounts[.energy] != nil && !fields.contains(where: wrong)
        SheetFrame(title: title, action: t[.save], enabled: ready, onAction: save) {
            Form {
                Section {
                    TextField(t[.nameLabel], text: $name)
                    if full {
                        TextField("\(t[.brandLabel]) (\(optional))", text: $brand)
                        TextField("\(t[.barcodeLabel]) (\(optional))", text: $code).keyboardType(.numberPad)
                        NumberField(label: "\(t[.servingWeight]) (\(optional))", text: $serving, unit: "g")
                    }
                }
                Section {
                    ForEach(fields, id: \.self) { nutrient in
                        NumberField(label: t.name(value: nutrient), text: Binding { values[nutrient] ?? "" } set: { values[nutrient] = $0 }, unit: nutrient.unit, problem: wrong(nutrient) ? t[.checkNumber] : nil)
                    }
                } header: { if full { Text(t[.per100g]) } } footer: { if full { Text(t[.unknownExplained]) } }
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .onAppear { if code.isEmpty { code = barcode ?? "" } }
    }

    private func save() {
        let made = TypedFood(
            name: name.trimmed, brand: brand.trimmed.nonEmpty, barcode: code.trimmed.nonEmpty,
            amounts: Nutrients(amounts: amounts.mapValues { $0.boxed }), serving: app.t.parse(text: serving)?.doubleValue.inside(0.1...10_000)
        )
        dismiss()
        onSave(made)
    }
}
