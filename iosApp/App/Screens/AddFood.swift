import CadansCore
import SwiftUI

/// Adds something to one meal: from the search, the scanner, a recipe, a saved meal or only the numbers.
struct AddFood: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let day: Day
    let meal: Meal
    @State private var quick = false
    @State private var plate = false
    @State private var ideas: [MealIdea]?

    var body: some View {
        let t = app.t
        FoodSearch(title: t.name(value: meal), action: t[.add], ideas: fitting, onPhoto: { plate = true }) { food, grams in
            _ = app.core.nutrition.log(food: food, grams: grams, meal: meal, day: day)
            done()
        } extra: { choose in
            let meals = (try? app.core.nutrition.savedMeals()) ?? []
            let recipes = (try? app.core.nutrition.recipes()) ?? []
            if !meals.isEmpty {
                Heading(title: t[.savedMeals])
                Rows(meals, id: \.id) { saved in
                    Button {
                        app.core.nutrition.logMeal(saved: saved, meal: meal, day: day)
                        done()
                    } label: { Entry(title: saved.name, note: saved.items.map(\.food.name).joined(separator: ", "), leads: false) }.pressable()
                }
            }
            if !recipes.isEmpty {
                Heading(title: t[.recipes])
                Rows(recipes, id: \.id) { recipe in
                    Button { choose(NutritionMath.shared.asFood(recipe: recipe)) } label: { Entry(title: recipe.name) }.pressable()
                }
            }
            Button(t[.quickAdd]) { quick = true }.flush().padding(.top, 8)
        }
        .reads($ideas) { try $0.mealIdeas(day: day, meal: meal) }
        .sheet(isPresented: $plate) {
            PlateSheet(meal: meal) { items in
                app.core.nutrition.logPlate(items: items, meal: meal, day: day)
                done()
            }
        }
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
        Feel.done()
        dismiss()
    }
}

private struct PlateButton: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 16) {
                Image(systemName: "camera.fill").font(.system(size: 24, weight: .bold)).accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(app.t[.plateOpen]).look(.name)
                    Quiet(app.t[.plateOpenNote])
                }
                .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
                Image(systemName: "arrow.forward").font(.system(size: 14, weight: .bold)).accessibilityHidden(true)
            }
            .foregroundStyle(ground.ink)
            .padding(20)
            .background(ground.panel, in: RoundedRectangle(cornerRadius: 30, style: .continuous))
            .accessibilityElement(children: .combine)
        }
        .pressable()
        .padding(.top, 16)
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

    /// What opens after the sheet that is there now.
    private struct Next {
        let id = UUID()
        let open: () -> Void
    }

    private enum Way: Identifiable {
        case scan, result(String), create(String?, Food?)
        var id: String {
            switch self {
            case .scan: "scan"
            case let .result(code): "result\(code)"
            case let .create(code, _): "create\(code ?? "")"
            }
        }
    }

    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.ground) private var ground
    let title: String
    let action: String
    var ideas: Fitting?
    /// Where a photo of the plate can fill in the whole meal.
    var onPhoto: (() -> Void)?
    let onPick: (Food, Double) -> Void
    @ViewBuilder let extra: (@escaping (Food) -> Void) -> Extra

    @State private var text = ""
    @State private var recent: [FoodLog]?
    @State private var found: [Food]?
    @State private var chosen: Chosen?
    @State private var way: Way?
    @State private var next: Next?

    var body: some View {
        let t = app.t
        NavigationStack {
            SearchPage(title: title, prompt: t[.searchFood], text: $text) {
                IconButton(symbol: "barcode.viewfinder", label: t[.scanBarcode], strong: true) { way = .scan }
            } content: {
                if text.trimmed.isEmpty {
                    if let onPhoto { PlateButton(action: onPhoto) }
                    if let ideas {
                        Heading(title: ideas.title)
                        Quiet(t[.mealIdeasNote]).padding(.bottom, 8)
                        Rows(ideas.ideas, id: \.name) { idea in
                            Button { ideas.onPick(idea) } label: { Entry(title: idea.name, note: t.about(idea: idea), leads: false) }.pressable()
                        }
                    }
                    Heading(title: t[.recentFoods])
                    if recent?.isEmpty == true { Quiet(t[.recentEmpty]) }
                    Rows(recent ?? [], id: \.id) { log in
                        row(log.food, "\(t.number(value: log.grams, decimals: 0)) g") { chosen = Chosen(food: log.food, grams: log.grams) }
                    }
                    extra { chosen = Chosen(food: $0) }
                } else if let found {
                    if found.isEmpty { EmptyNote(text: t.with(key: .searchFoodEmpty, first: text.trimmed)) }
                    Rows(found, id: \.code) { food in row(food, nil) { chosen = Chosen(food: food) } }
                }
                Button(t[.createFood]) { way = .create(nil, nil) }.flush().padding(.top, 8)
            }
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button(t[.cancel]) { dismiss() } } }
        }
        .sheetLook(ground)
        .reads($recent) { try $0.nutrition.recent(max: 25) }
        .reads($found, key: text) { try text.trimmed.isEmpty ? [] : $0.nutrition.search(text: text) }
        .sheet(item: $chosen) { choice in
            PortionSheet(food: choice.food, initial: choice.grams ?? choice.food.servingGrams?.doubleValue ?? 100, action: action) {
                onPick(choice.food, $0)
                dismiss()
            }
        }
        .sheet(item: $way, onDismiss: goOn) { way in
            switch way {
            case .scan: ScannerSheet(onCode: scanned)
            case let .result(code):
                ScanResult(code: code, onFood: { food in openNext { chosen = Chosen(food: food) } }, onCreate: { start in openNext { self.way = .create(code, start) } })
            case let .create(code, start):
                FoodForm(title: t[.createFood], barcode: code, full: true, start: start) { made in
                    let food = app.create(made)
                    openNext { chosen = Chosen(food: food) }
                }
            }
        }
    }

    private func row(_ food: Food, _ amount: String?, action: @escaping () -> Void) -> some View {
        let energy = food.per100g[.energy].map { "\(app.t.kcal(value: $0)) / 100 g" }
        return Button(action: action) { Entry(title: food.name, note: [food.brand, amount, energy].compactMap { $0 }.joined(separator: " · "), leads: false) }.pressable()
    }

    private func scanned(_ code: String) {
        let food = app.core.nutrition.byBarcode(code: code)
        openNext { if let food { chosen = Chosen(food: food) } else { way = .result(code) } }
    }

    /// The next sheet waits until this one has gone. iOS can forget a sheet that is asked for while another one still closes.
    private func openNext(_ open: @escaping () -> Void) {
        let waiting = Next(open: open)
        next = waiting
        way = nil
        Task {
            // In case iOS never says that it has gone.
            try? await Task.sleep(for: .seconds(2))
            if next?.id == waiting.id { goOn() }
        }
    }

    private func goOn() {
        let waiting = next
        next = nil
        waiting?.open()
    }
}

extension AppModel {
    /// Keeps what somebody typed over from a label, and sends it to who runs the app when they agreed to that.
    func create(_ made: TypedFood) -> Food {
        let food = core.nutrition.createFood(name: made.name, brand: made.brand, barcode: made.barcode, per100g: made.amounts, servingGrams: made.serving?.boxed)
        if made.share { Task { _ = try? await core.products.share(food: food) } }
        return food
    }
}

/// Looks further for a barcode that the app does not know by itself, and says what is known already.
private struct ScanResult: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.ground) private var ground
    let code: String
    let onFood: (Food) -> Void
    let onCreate: (Food?) -> Void
    @State private var answer: Scanned?

    var body: some View {
        let t = app.t
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    if let answer {
                        let known = answer.start
                        EmptyNote(
                            title: known.map { [$0.name, $0.brand].compactMap { $0 }.joined(separator: " · ") } ?? t[.productUnknown],
                            text: "\(t[known == nil ? .productUnknownBody : .productAlmostBody]) (\(code))", action: t[.createFood]
                        ) { onCreate(known) }
                        if answer.offline {
                            Quiet(t[.productNowhere])
                            Button(t[.retry]) { Task { await look() } }.flush()
                        }
                        if !app.core.products.online {
                            AskOnline {
                                app.core.products.online = true
                                Task { await look() }
                            }
                        }
                    } else {
                        HStack(spacing: 12) {
                            ProgressView()
                            Quiet(t[.productLoading])
                        }
                        .accessibilityElement(children: .combine)
                    }
                }
                .padding(20)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button(t[.close]) { dismiss() } } }
        }
        .presentationDetents([.medium, .large])
        .sheetLook(ground)
        .task { await look() }
    }

    private func look() async {
        withAnimation(.settle) { answer = nil }
        guard let found = try? await app.core.products.scan(code: code) else { return }
        if let food = found.food { onFood(food) } else { withAnimation(.settle) { answer = found } }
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
    /// Whether deleting needs a second tap.
    var asks = false
    var onDelete: (() -> Void)?
    /// Whoever shows this sheet puts another one in its place.
    var onOther: (() -> Void)?
    let onDone: (Double) -> Void
    @State private var asking = false
    @State private var text = ""

    private var grams: Double? { app.t.parse(text: text)?.doubleValue.inside(0.1...10_000) }

    var body: some View {
        let t = app.t
        let macros = Nutrient.companion.macros
        Drawer {
            VStack(alignment: .leading, spacing: 4) {
                Headline(food.name, .subhead)
                Quiet([food.brand, t.name(value: food.source)].compactMap { $0 }.joined(separator: " · "))
            }
            NumberField(label: t[.amountGrams], text: $text, unit: "g", problem: text.isEmpty || grams != nil ? nil : t[.checkNumber]).framed(wrong: !text.isEmpty && grams == nil)
            Flow {
                if let serving = food.servingGrams?.doubleValue {
                    ForEach([1.0, 2.0], id: \.self) { count in
                        let amount = t.number(value: serving * count, decimals: 1)
                        Button("\(Int(count)) × \(t.serving(label: food.servingLabel)) (\(amount) g)") { text = amount }.soft()
                    }
                }
                Button("100 g") { text = "100" }.soft()
            }
            Flow(spacing: 24) {
                ForEach(macros, id: \.self) { nutrient in
                    VStack(alignment: .leading, spacing: 0) {
                        Rolling(food.per100g[nutrient].map { t.number(value: $0 * (grams ?? 0) / 100, decimals: 0) } ?? "–", .small)
                        Quiet(nutrient == .energy ? "kcal" : t.name(value: nutrient))
                    }
                    .accessibilityElement(children: .combine)
                }
            }
            if macros.contains(where: { food.per100g[$0] == nil }) { Quiet(t[.unknownExplained]) }
            Go(action, symbol: "checkmark") {
                guard let grams else { return }
                dismiss()
                onDone(grams)
            }
            .disabled(grams == nil)
            if let onOther { Button(action: onOther) { Text(t[.recipeLinkOther]).frame(maxWidth: .infinity) }.soft() }
            if let onDelete {
                let gone = {
                    dismiss()
                    onDelete()
                }
                Button(role: .destructive) { if asks { asking = true } else { gone() } } label: { Text(t[.delete_]).frame(maxWidth: .infinity) }
                    .flush()
                    .confirm("\(t[.delete_]): \(food.name)", t[.deleteBody], action: t[.delete_], shown: $asking, onConfirm: gone)
            }
        }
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
    /// Whether it goes to who runs the app, for everybody.
    let share: Bool
}

/// With `full` a food per 100 g for the own list, otherwise only the numbers of one meal. `start` is what is known already.
struct FoodForm: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let title: String
    let barcode: String?
    let full: Bool
    var start: Food?
    /// Whether the form can offer to share it with everybody.
    var shares = true
    let onSave: (TypedFood) -> Void
    @State private var name = ""
    @State private var brand = ""
    @State private var code = ""
    @State private var serving = ""
    @State private var values: [Nutrient: String] = [:]
    @State private var share = true
    @State private var photo = false
    @State private var label: LabelReading?

    private var canShare: Bool { full && shares && app.core.products.canShare && app.core.products.isBarcode(code: code.trimmed) }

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
            Fields {
                Section {
                    Words(t[.nameLabel], text: $name)
                    if full {
                        Words("\(t[.brandLabel]) (\(optional))", text: $brand)
                        Words("\(t[.barcodeLabel]) (\(optional))", text: $code).keyboardType(.numberPad)
                        NumberField(label: "\(t[.servingWeight]) (\(optional))", text: $serving, unit: "g")
                    }
                }
                if full {
                    Section {
                        Button { photo = true } label: { Label(t[.labelTitle], systemImage: "doc.viewfinder") }.accessibilityIdentifier("labelPhoto")
                    } footer: {
                        if let label {
                            VStack(alignment: .leading, spacing: 4) {
                                Text(t[label.sure ? .labelSure : .labelUnsure]).look(.label)
                                if label.per100g[.sodium] != nil { Quiet(t[.labelSalt]) }
                            }
                        }
                    }
                }
                Section {
                    ForEach(fields, id: \.self) { nutrient in
                        NumberField(label: t.name(value: nutrient), text: Binding { values[nutrient] ?? "" } set: { values[nutrient] = $0 }, unit: nutrient.unit, problem: wrong(nutrient) ? t[.checkNumber] : nil)
                    }
                } header: { if full { Text(t[.per100g]).look(.name).textCase(nil) } } footer: { if full { Quiet(t[.unknownExplained]) } }
                if canShare {
                    Section { Toggle(t[.productShare], isOn: $share) } footer: { Quiet(t[app.core.admin?.allowed == true ? .productShareNow : .productShareBody]) }
                }
            }
        }
        .onAppear(perform: fill)
        .sheet(isPresented: $photo) { LabelSheet(onRead: take) }
    }

    private func take(_ read: LabelReading) {
        label = read
        for nutrient in fields {
            if let amount = read.per100g[nutrient] { values[nutrient] = app.t.number(value: amount, decimals: nutrient.unit == "g" ? 2 : 0) }
        }
    }

    private func fill() {
        guard code.isEmpty, name.isEmpty, values.isEmpty else { return }
        code = barcode ?? ""
        guard let start else { return }
        name = start.name
        brand = start.brand ?? ""
        serving = start.servingGrams.map { app.t.number(value: $0.doubleValue, decimals: 1) } ?? ""
        for nutrient in fields { values[nutrient] = start.per100g[nutrient].map { app.t.number(value: $0, decimals: 1) } }
    }

    private func save() {
        let made = TypedFood(
            name: name.trimmed, brand: brand.trimmed.nonEmpty, barcode: code.trimmed.nonEmpty,
            amounts: Nutrients(amounts: amounts.mapValues { $0.boxed }), serving: app.t.parse(text: serving)?.doubleValue.inside(0.1...10_000), share: canShare && share
        )
        dismiss()
        onSave(made)
    }
}
