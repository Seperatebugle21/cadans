import CadansCore
import SwiftUI

private struct FoodDay {
    let logs: [FoodLog]
    let planned: [FoodLog]
    let summary: DayNutrition
    let target: NutritionTarget
    let water: Int
}

/// Which sheet of the food screen is open.
private enum FoodSheet: Identifiable {
    case add(Meal), edit(FoodLog), day
    var id: String {
        switch self {
        case let .add(meal): "add\(meal.name)"
        case let .edit(log): log.id
        case .day: "day"
        }
    }
}

struct FoodDayScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var chosen: Day?
    @State private var data: FoodDay?
    @State private var sheet: FoodSheet?
    @State private var deleted: FoodLog?
    @State private var naming: Meal?
    @State private var name = ""

    private var day: Day { chosen ?? app.core.today }
    private var coming: Bool { day.isAfter(app.core.today) }

    var body: some View {
        let t = app.t
        let day = day
        Page(title: t[.tabFood], large: false) {
            days.listRowSeparator(.hidden)
            if let data { totals(data).listRowSeparator(.hidden) }
        } main: {
            if let data { ForEach(Meal.entries, id: \.self) { meal(meal: $0, data) } }
        } side: {
            if let data, !coming {
                Block(title: t[.cardWater], symbol: "drop.fill", tint: Palette.recover) { WaterBlock(day: day, water: data.water, goal: Int(data.target.waterMl)) }
            }
        }
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                Button(t[.shoppingList], systemImage: "cart") { router.open(.shopping) }
                Menu(t[.more], systemImage: "ellipsis") {
                    Button(t[.recipes], systemImage: "book") { router.open(.recipes) }
                    Button(t[.targets], systemImage: "target") { router.open(.targets) }
                    Button(t[.allNutrients], systemImage: "list.bullet") { router.open(.nutrients(day)) }
                    Button(t[.theCopyFromYesterday], systemImage: "doc.on.doc") { app.core.nutrition.doCopyDay(from: day.shifted(-1), to: day, meal: nil) }
                }
            }
        }
        .reads($data, key: day) { FoodDay(logs: $0.nutrition.logs(day: day), planned: $0.nutrition.planned(day: day), summary: $0.nutrition.summary(day: day), target: $0.profiles.target(), water: Int($0.nutrition.water(day: day))) }
        .sheet(item: $sheet) { sheet in
            switch sheet {
            case let .add(meal): AddFood(day: day, meal: meal)
            case let .edit(log):
                PortionSheet(food: log.food, initial: log.grams, action: t[.save], onDelete: { delete(log) }) { app.core.nutrition.update(entry: log.with(grams: $0)) }
            case .day: DaySheet(day: day) { chosen = $0 == app.core.today ? nil : $0 }
            }
        }
        .overlay(alignment: .bottom) { undo }
        .nameAlert(t[.saveAsMeal], shown: Binding { naming != nil } set: { if !$0 { naming = nil } }, text: $name) { name in
            if let naming { _ = app.core.nutrition.saveMeal(name: name, day: day, meal: naming) }
        }
    }

    private var days: some View {
        let t = app.t
        let today = app.core.today
        return HStack {
            IconButton(symbol: "chevron.backward", label: t.relative(day: day.shifted(-1))) { chosen = day.shifted(-1) }
            Button(t.relative(day: day)) { sheet = .day }.font(.headline).buttonStyle(.borderless).frame(maxWidth: .infinity, minHeight: 44)
            IconButton(symbol: "chevron.forward", label: t.relative(day: day.shifted(1)), tint: day == app.core.nutrition.lastPlanDay ? Palette.rule : Palette.accent) {
                let next = day.shifted(1)
                chosen = next == today ? nil : next
            }
            .disabled(day == app.core.nutrition.lastPlanDay)
        }
    }

    private func totals(_ data: FoodDay) -> some View {
        let t = app.t
        let parts: [(Nutrient, KotlinInt?)] = [(.protein, data.target.proteinG), (.carbs, data.target.carbsG), (.fat, data.target.fatG)]
        return VStack(alignment: .leading, spacing: 16) {
            if coming {
                VStack(alignment: .leading, spacing: 2) {
                    Text(t[.planned]).font(.headline).foregroundStyle(Palette.fuel)
                    Quiet(t[.plannedBody])
                }
            }
            EnergyLine(food: data.summary, target: data.target)
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .top, spacing: 16) { macros(parts, data) }
                VStack(alignment: .leading, spacing: 16) { macros(parts, data) }
            }
            Button(t[.allNutrients]) { router.open(.nutrients(day)) }.buttonStyle(.borderless).frame(minHeight: 44)
        }
        .padding(.vertical, 8)
    }

    private func macros(_ parts: [(Nutrient, KotlinInt?)], _ data: FoodDay) -> some View {
        let t = app.t
        return ForEach(parts, id: \.0) { nutrient, goal in
            let amount = data.summary.amount(nutrient)
            VStack(alignment: .leading, spacing: 6) {
                Text(t.name(value: nutrient)).font(.subheadline).foregroundStyle(Palette.quiet)
                Text(goal.map { "\(t.number(value: amount, decimals: 0)) / \($0) g" } ?? "\(t.number(value: amount, decimals: 0)) g").font(.headline).monospacedDigit().fixedSize()
                if let goal { Meter(value: amount, goal: goal.doubleValue, color: Palette.fuel, label: "") }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .combine)
        }
    }

    @ViewBuilder
    private func meal(meal: Meal, _ data: FoodDay) -> some View {
        let t = app.t
        let logs = data.logs.filter { $0.meal == meal }
        let planned = data.planned.filter { $0.meal == meal }
        let energy = data.summary.byMeal[meal]?.doubleValue ?? 0
        HStack {
            Text(t.name(value: meal)).font(.headline).accessibilityAddTraits(.isHeader)
            Spacer()
            if energy > 0 { Text(t.kcal(value: energy)).monospacedDigit() }
            IconButton(symbol: "plus", label: "\(t[.addFood]): \(t.name(value: meal))") { sheet = .add(meal) }
        }
        .padding(.top, 10)
        .listRowSeparator(.hidden, edges: .bottom)
        ForEach(logs, id: \.id) { row($0) }
        ForEach(planned, id: \.id) { log in
            if coming { row(log) } else {
                HStack {
                    row(log, state: t[.planned])
                    IconButton(symbol: "checkmark.circle", label: "\(t[.markEaten]): \(log.food.name)") { app.core.nutrition.markEaten(id: log.id) }
                }
                .listRowSeparator(.hidden)
            }
        }
        if (coming ? planned : logs).count > 1 {
            Button(t[.saveAsMeal]) {
                name = t.name(value: meal)
                naming = meal
            }
            .buttonStyle(.borderless).padding(.vertical, 10).listRowSeparator(.hidden)
        }
    }

    private func row(_ log: FoodLog, state: String? = nil) -> some View {
        let t = app.t
        let amount = log.food.source == .quickadd ? nil : "\(t.number(value: log.grams, decimals: 0)) g"
        return Button { sheet = .edit(log) } label: {
            Line(label: log.food.name, value: log.nutrients[.energy].map { t.kcal(value: $0) } ?? "–", note: [state, log.food.brand, amount].compactMap { $0 }.joined(separator: " · ").nonEmpty)
        }
        .buttonStyle(.plain)
        .listRowSeparator(.hidden)
        .swipeActions { Button(t[.delete_], systemImage: "trash", role: .destructive) { delete(log) } }
    }

    private func delete(_ log: FoodLog) {
        app.core.nutrition.delete(id: log.id)
        deleted = log
    }

    @ViewBuilder
    private var undo: some View {
        if let log = deleted {
            HStack(spacing: 12) {
                Text("\(log.food.name): \(app.t[.deleted])").lineLimit(2).frame(maxWidth: .infinity, alignment: .leading)
                Button(app.t[.undo]) {
                    app.core.nutrition.undoDelete(id: log.id)
                    deleted = nil
                }
                .fontWeight(.semibold).frame(minHeight: 44)
            }
            .padding(.horizontal, 16).padding(.vertical, 4)
            .background(.regularMaterial, in: RoundedRectangle(cornerRadius: 16))
            .padding(16)
            .frame(maxWidth: pageWidth)
            .task(id: log.id) {
                AccessibilityNotification.Announcement("\(log.food.name): \(app.t[.deleted])").post()
                try? await Task.sleep(for: .seconds(6))
                if !Task.isCancelled { deleted = nil }
            }
        }
    }
}

private struct DaySheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let day: Day
    let onPick: (Day) -> Void

    var body: some View {
        DatePicker(app.t[.dateLabel], selection: Binding { day.date } set: {
            onPick(Day.from($0))
            dismiss()
        }, in: ...app.core.nutrition.lastPlanDay.date, displayedComponents: .date)
            .datePickerStyle(.graphical)
            .padding()
            .presentationDetents([.medium, .large])
    }
}

struct ShoppingScreen: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @State private var list: [ShoppingItem]?

    var body: some View {
        let t = app.t
        Page(title: t[.shoppingList]) {
            if let list {
                if list.isEmpty { EmptyNote(text: t[.shoppingEmpty], action: t[.tabFood]) { dismiss() } }
                ForEach(list, id: \.food.code) { item in
                    Button { app.core.nutrition.setBought(item: item, bought: !item.bought) } label: {
                        HStack(spacing: 14) {
                            Image(systemName: item.bought ? "checkmark.circle.fill" : "circle").font(.title3).foregroundStyle(item.bought ? Palette.accent : Palette.quiet).accessibilityHidden(true)
                            Line(label: item.food.name, value: "\(t.number(value: item.grams, decimals: 0)) g", note: item.food.brand).strikethrough(item.bought)
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(item.bought ? .isSelected : [])
                }
            }
        }
        .toolbar {
            if let list, list.contains(where: { !$0.bought }) { ShareLink(item: t.shoppingText(items: list)) { Label(t[.share], systemImage: "square.and.arrow.up") } }
        }
        .reads($list) { $0.nutrition.shoppingList() }
    }
}

struct NutrientsScreen: View {
    @Environment(AppModel.self) private var app
    let day: Day
    @State private var summary: DayNutrition?

    var body: some View {
        let t = app.t
        Page(title: t[.allNutrients]) {
            if let summary {
                if summary.items == 0 { EmptyNote(text: t[.nothingLoggedYet]) } else {
                    Quiet(t[.unknownExplained]).padding(.vertical, 8).listRowSeparator(.hidden)
                    ForEach(Nutrient.entries, id: \.self) { nutrient in
                        let total = summary.totals[nutrient]
                        Line(
                            label: t.name(value: nutrient), value: total.map { t.amount(nutrient: nutrient, value: $0.amount) } ?? t[.unknownValue],
                            note: total.flatMap { $0.complete ? nil : t.with(key: .knownFor, first: $0.knownFor, second: $0.items) }
                        )
                    }
                }
            }
        }
        .reads($summary, key: day) { $0.nutrition.summary(day: day) }
    }
}

struct TargetsScreen: View {
    private struct Shown {
        let target: NutritionTarget
        let proposal: TargetProposal?
        let minor: Bool
        let energy: [DayValue]
    }

    @Environment(AppModel.self) private var app
    @State private var data: Shown?

    var body: some View {
        let t = app.t
        Form {
            if let data {
                current(data)
                if !data.minor { ManualTarget(target: data.target).id(data.target) }
                Section(t[.waterGoal]) {
                    Stepper(value: Binding { Int(data.target.waterMl) } set: { app.core.profiles.setWaterGoal(millilitres: Int32($0)) }, in: 500...6000, step: 250) {
                        Text("\(t.number(value: Double(data.target.waterMl), decimals: 0)) ml").monospacedDigit()
                    }
                }
                if data.energy.count > 1 { Section(t.name(value: Nutrient.energy)) { chart(data).padding(.vertical, 8) } }
            }
        }
        .scrollDismissesKeyboard(.interactively)
        .navigationTitle(t[.targets])
        .navigationBarTitleDisplayMode(.inline)
        .reads($data) { core in
            let today = core.today
            return Shown(
                target: core.profiles.target(), proposal: core.profiles.suggestedTarget(),
                minor: core.profiles.profile()?.ageBandOn(day: today).isMinor ?? true, energy: core.nutrition.trend(nutrient: .energy, from: today.shifted(-29), to: today)
            )
        }
    }

    private func current(_ data: Shown) -> some View {
        let t = app.t
        let target = data.target
        let grams: [(Nutrient, KotlinInt?)] = [(.protein, target.proteinG), (.carbs, target.carbsG), (.fat, target.fatG), (.fiber, target.fiberG)]
        return Section {
            if let energy = target.energyKcal {
                LabeledContent(t.name(value: Nutrient.energy)) { Text(t.kcal(value: energy.doubleValue)).monospacedDigit() }
                LabeledContent(t[target.manual ? .targetManual : .targetSuggested], value: t.name(value: target.aim))
            }
            ForEach(grams, id: \.0) { nutrient, amount in
                if let amount { LabeledContent(t.name(value: nutrient), value: "\(amount) g") }
            }
            if let proposal = data.proposal {
                ForEach(proposal.notes.sorted { $0.ordinal < $1.ordinal }, id: \.self) { Quiet(t.name(value: $0)) }
                if let resting = proposal.restingKcal, let maintenance = proposal.maintenanceKcal { Quiet(t.with(key: .targetHow, first: resting, second: maintenance)) }
                if target.manual { Button(t[.useSuggested]) { app.core.profiles.useSuggestedTarget() } }
            }
        }
    }

    private func chart(_ data: Shown) -> some View {
        let t = app.t
        let days = Dictionary(uniqueKeysWithValues: data.energy.map { ($0.day.toEpochDays(), $0.value) })
        let first = data.energy[0].day
        let count = Int(data.energy[data.energy.count - 1].day.toEpochDays() - first.toEpochDays()) + 1
        let points = (0..<count).map { offset in
            let day = first.shifted(offset)
            return Point(x: Double(offset), label: t.date(day: day), value: days[day.toEpochDays()])
        }
        return SeriesChart(
            title: t.name(value: Nutrient.energy), points: points, color: Palette.fuel, format: { t.kcal(value: $0) }, bars: true,
            reference: data.target.energyKcal.map { Reference(value: $0.doubleValue, label: t.with(key: .goalValue, first: t.number(value: $0.doubleValue, decimals: 0))) }
        )
    }
}

private struct ManualTarget: View {
    @Environment(AppModel.self) private var app
    let target: NutritionTarget
    @State private var energy: String
    @State private var protein: String
    @State private var carbs: String
    @State private var fat: String
    @State private var problem: String?

    init(target: NutritionTarget) {
        self.target = target
        func text(_ value: KotlinInt?) -> String { value.map { "\($0)" } ?? "" }
        _energy = State(initialValue: text(target.energyKcal))
        _protein = State(initialValue: text(target.proteinG))
        _carbs = State(initialValue: text(target.carbsG))
        _fat = State(initialValue: text(target.fatG))
    }

    var body: some View {
        let t = app.t
        Section(t[.targetManual]) {
            NumberField(label: t.name(value: Nutrient.energy), text: $energy, unit: "kcal", whole: true, problem: problem).onChange(of: energy) { problem = nil }
            NumberField(label: t.name(value: Nutrient.protein), text: $protein, unit: "g", whole: true)
            NumberField(label: t.name(value: Nutrient.carbs), text: $carbs, unit: "g", whole: true)
            NumberField(label: t.name(value: Nutrient.fat), text: $fat, unit: "g", whole: true)
            Button(t[.save]) {
                let refused = app.core.profiles.setManualTarget(target: target.manual(energy: Int(energy), protein: Int(protein), carbs: Int(carbs), fat: Int(fat)))
                problem = refused.map { t.name(value: $0) }
            }
            .disabled(Int(energy) == nil)
        }
    }
}

struct RecipesScreen: View {
    private struct Own {
        let recipes: [Recipe]
        let meals: [SavedMeal]
    }

    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @State private var own: Own?

    var body: some View {
        let t = app.t
        Page(title: t[.recipes]) {
            if let own {
                if own.recipes.isEmpty { EmptyNote(text: t[.recipesEmpty], action: t[.theNewRecipe]) { router.open(.recipe(nil)) } }
                ForEach(own.recipes, id: \.id) { recipe in
                    NavigationLink(value: Route.recipe(recipe.id)) { Entry(title: recipe.name, note: recipe.ingredients.map(\.food.name).joined(separator: ", ")) }
                }
                if !own.meals.isEmpty {
                    Heading(title: t[.savedMeals]).padding(.top, 14).listRowSeparator(.hidden)
                    ForEach(own.meals, id: \.id) { meal in
                        HStack {
                            Entry(title: meal.name, note: meal.items.map(\.food.name).joined(separator: ", "))
                            IconButton(symbol: "trash", label: "\(t[.delete_]): \(meal.name)", tint: Palette.quiet) { app.core.nutrition.deleteMeal(id: meal.id) }
                        }
                    }
                }
            }
        }
        .toolbar { Button(t[.theNewRecipe], systemImage: "plus") { router.open(.recipe(nil)) } }
        .reads($own) { Own(recipes: $0.nutrition.recipes(), meals: $0.nutrition.savedMeals()) }
    }
}

struct RecipeEditor: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    let id: String?
    @State private var name = ""
    @State private var ingredients: [Ingredient] = []
    @State private var servings = "1"
    @State private var cooked = ""
    @State private var loaded = false
    @State private var adding = false
    @State private var editing: Int?
    @State private var deleting = false

    private var count: Double? { app.t.parse(text: servings)?.doubleValue.inside(0.01...100) }
    private var cookedGrams: Double? { app.t.parse(text: cooked)?.doubleValue.inside(0.01...100_000) }

    var body: some View {
        let t = app.t
        Form {
            TextField(t[.nameLabel], text: $name)
            Section {
                NumberField(label: t[.servings], text: $servings, problem: count == nil ? t[.checkNumber] : nil)
                NumberField(label: t[.cookedWeight], text: $cooked, unit: "g")
            }
            Section(t[.ingredients]) {
                ForEach(Array(ingredients.enumerated()), id: \.offset) { index, item in
                    Button { editing = index } label: { Line(label: item.food.name, value: "\(t.number(value: item.grams, decimals: 0)) g", note: item.food.brand) }.buttonStyle(.plain)
                }
                .onDelete { ingredients.remove(atOffsets: $0) }
                Button(t[.addIngredient], systemImage: "plus") { adding = true }
            }
            if !ingredients.isEmpty, let count { portion(count) }
            if id != nil { Button(t[.delete_], role: .destructive) { deleting = true }.foregroundStyle(Palette.danger) }
        }
        .scrollDismissesKeyboard(.interactively)
        .navigationTitle(t[id == nil ? .theNewRecipe : .edit])
        .navigationBarTitleDisplayMode(.inline)
        .toolbar { ToolbarItem(placement: .confirmationAction) { Button(t[.save], action: save).disabled(name.trimmed.isEmpty || ingredients.isEmpty || count == nil) } }
        .sheet(isPresented: $adding) { NavigationStack { FoodSearch(title: t[.addIngredient], action: t[.add]) { ingredients.append(Ingredient(food: $0, grams: $1)) } } }
        .sheet(isPresented: Binding { editing != nil } set: { if !$0 { editing = nil } }) {
            if let index = editing, ingredients.indices.contains(index) {
                let item = ingredients[index]
                PortionSheet(food: item.food, initial: item.grams, action: t[.save], onDelete: { ingredients.remove(at: index) }) { ingredients[index] = Ingredient(food: item.food, grams: $0) }
            }
        }
        .confirm(t[.delete_], t[.discardWorkoutBody], action: t[.delete_], shown: $deleting) {
            if let id { app.core.nutrition.deleteRecipe(id: id) }
            dismiss()
        }
        .onAppear {
            guard !loaded else { return }
            loaded = true
            guard let old = app.core.nutrition.recipes().first(where: { $0.id == id }) else { return }
            name = old.name
            ingredients = old.ingredients
            servings = t.number(value: old.servings, decimals: 1)
            cooked = old.cookedGrams.map { t.number(value: $0.doubleValue, decimals: 0) } ?? ""
        }
    }

    private func save() {
        guard let count else { return }
        _ = app.core.nutrition.saveRecipe(id: id, name: name.trimmed, ingredients: ingredients, servings: count, cookedGrams: cookedGrams?.boxed)
        dismiss()
    }

    private func portion(_ count: Double) -> some View {
        let t = app.t
        let food = NutritionMath.shared.asFood(recipe: Recipe(id: "", name: name, ingredients: ingredients, servings: count, cookedGrams: cookedGrams?.boxed))
        let grams = food.servingGrams?.doubleValue ?? 100
        return Section(t[.portion]) {
            ForEach(Nutrient.companion.macros, id: \.self) { nutrient in
                LabeledContent(t.name(value: nutrient), value: food.per100g[nutrient].map { t.amount(nutrient: nutrient, value: $0 * grams / 100) } ?? t[.unknownValue])
            }
        }
    }
}

extension Double {
    /// Nil when the number is outside the range.
    func inside(_ range: ClosedRange<Double>) -> Double? { range.contains(self) ? self : nil }
}
