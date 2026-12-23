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
    @Environment(\.ground) private var ground
    @Environment(\.evening) private var evening
    @Environment(\.barRoom) private var barRoom
    @Environment(\.accessibilityReduceMotion) private var still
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
        Page(title: t[.tabFood]) {
            days
            if let data { totals(data) }
        } main: {
            if let data { ForEach(Meal.entries, id: \.self) { block(meal: $0, data) } }
        } side: {
            if let data, !coming { water(data) }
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
        .onChange(of: data?.logs.count) { _, count in trace("on screen now \(count ?? -1)") }
        .reads($data, key: day) { core in
            let logs = core.nutrition.logs(day: day)
            trace("in the store \(logs.count) in the trash \(core.store.trash().count)")
            return FoodDay(logs: logs, planned: core.nutrition.planned(day: day), summary: core.nutrition.summary(day: day), target: core.profiles.target(), water: Int(core.nutrition.water(day: day)))
        }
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
        return HStack(spacing: 8) {
            IconButton(symbol: "chevron.backward", label: t.relative(day: day.shifted(-1))) { chosen = day.shifted(-1) }
            Button { sheet = .day } label: { Text(t.relative(day: day)).frame(maxWidth: .infinity) }.soft()
            IconButton(symbol: "chevron.forward", label: t.relative(day: day.shifted(1))) {
                let next = day.shifted(1)
                chosen = next == today ? nil : next
            }
            .disabled(day == app.core.nutrition.lastPlanDay)
        }
    }

    @ViewBuilder
    private func totals(_ data: FoodDay) -> some View {
        let t = app.t
        if coming {
            VStack(alignment: .leading, spacing: 2) {
                Text(t[.planned]).look(.title)
                Quiet(t[.plannedBody])
            }
            .padding(.top, 20)
        }
        EnergyRing(food: data.summary, target: data.target)
        Tubes(items: tubes(data))
        Button(t[.allNutrients]) { router.open(.nutrients(day)) }.flush().padding(.top, 4)
    }

    private func tubes(_ data: FoodDay) -> [Tube] {
        let t = app.t
        let parts: [(Nutrient, KotlinInt?)] = [(.protein, data.target.proteinG), (.carbs, data.target.carbsG), (.fat, data.target.fatG)]
        return parts.map { nutrient, goal in
            let amount = data.summary.amount(nutrient)
            let name = t.name(value: nutrient)
            let shown = "\(t.number(value: amount, decimals: 0)) g"
            let of = goal.map { t.with(key: .ofTarget, first: "\($0) g") }
            return Tube(name: name, amount: shown, goal: of, share: goal.map { amount / $0.doubleValue }, spoken: [name, shown, of].compactMap { $0 }.joined(separator: " "))
        }
    }

    private func water(_ data: FoodDay) -> some View {
        let sky = Hue.sky.ground(evening: evening)
        let goal = max(Double(data.target.waterMl), 1)
        return VStack(alignment: .leading, spacing: 6) {
            Text(app.t[.cardWater]).look(.name).accessibilityAddTraits(.isHeader)
            WaterBlock(day: day, water: data.water, goal: Int(data.target.waterMl))
        }
        .environment(\.ground, sky.onCard)
        .padding(24)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background {
            ZStack {
                sky.field
                Rising(share: min(Double(data.water) / goal, 1), color: sky.water)
            }
        }
        .clipShape(RoundedRectangle(cornerRadius: 38, style: .continuous))
        .painted(.sky)
        .padding(.top, 24)
    }

    private func block(meal: Meal, _ data: FoodDay) -> some View {
        let t = app.t
        let logs = data.logs.filter { $0.meal == meal }
        let planned = data.planned.filter { $0.meal == meal }
        let energy = data.summary.byMeal[meal]?.doubleValue ?? 0
        return VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 12) {
                Text(t.name(value: meal)).look(.title).accessibilityAddTraits(.isHeader).frame(maxWidth: .infinity, alignment: .leading)
                if energy > 0 { Text(t.kcal(value: energy)).look(.label).monospacedDigit().foregroundStyle(ground.quiet).contentTransition(.numericText(value: energy)) }
                IconButton(symbol: "plus", label: "\(t[.addFood]): \(t.name(value: meal))", strong: true) { sheet = .add(meal) }
            }
            .frame(minHeight: 52)
            ForEach(logs, id: \.id) { row($0).transition(drops) }
            ForEach(planned, id: \.id) { log in
                if coming { row(log) } else {
                    HStack(spacing: 12) {
                        row(log, state: t[.planned])
                        IconButton(symbol: "checkmark", label: "\(t[.markEaten]): \(log.food.name)", strong: true) {
                            app.core.nutrition.markEaten(id: log.id)
                            Feel.done()
                        }
                    }
                }
            }
            if (coming ? planned : logs).count > 1 {
                Button(t[.saveAsMeal]) {
                    name = t.name(value: meal)
                    naming = meal
                }
                .flush()
            }
        }
        .padding(.top, 20)
        .animation(still ? nil : .settle, value: logs.map(\.id))
    }

    private var drops: AnyTransition { still ? .opacity : .move(edge: .top).combined(with: .opacity) }

    private func row(_ log: FoodLog, state: String? = nil) -> some View {
        let t = app.t
        let amount = log.food.source == .quickadd ? nil : "\(t.number(value: log.grams, decimals: 0)) g"
        return Button { sheet = .edit(log) } label: {
            Line(label: log.food.name, value: log.nutrients[.energy].map { t.kcal(value: $0) } ?? "–", note: [state, log.food.brand, amount].compactMap { $0 }.joined(separator: " · ").nonEmpty)
        }
        .pressable()
    }

    private func delete(_ log: FoodLog) {
        app.core.nutrition.delete(id: log.id)
        trace("deleted \(log.id.prefix(6)), now \(app.core.nutrition.logs(day: day).count)")
        withAnimation(.settle) { deleted = log }
    }

    @ViewBuilder
    private var undo: some View {
        let night = Hue.night.ground(evening: evening)
        if let log = deleted {
            HStack(spacing: 12) {
                Text("\(log.food.name): \(app.t[.deleted])").look(.label).lineLimit(2).frame(maxWidth: .infinity, alignment: .leading)
                Button(app.t[.undo]) {
                    app.core.nutrition.undoDelete(id: log.id)
                    trace("undo pressed for \(log.id.prefix(6)), now \(app.core.nutrition.logs(day: day).count)")
                    withAnimation(.settle) { deleted = nil }
                }
                .soft()
            }
            .padding(.leading, 24).padding(.trailing, 8).padding(.vertical, 8)
            .background(night.field, in: Capsule())
            .standing(on: night)
            .padding(.horizontal, 16).padding(.bottom, barRoom)
            .frame(maxWidth: pageWidth)
            .transition(still ? .opacity : .move(edge: .bottom).combined(with: .opacity))
            .task(id: log.id) {
                AccessibilityNotification.Announcement("\(log.food.name): \(app.t[.deleted])").post()
                try? await Task.sleep(for: .seconds(8))
                trace("the way back goes away, cancelled: \(Task.isCancelled)")
                if !Task.isCancelled { withAnimation(.settle) { deleted = nil } }
            }
        }
    }
}

/// The plate of the day: how full it is, and in the middle what is left.
private struct EnergyRing: View {
    @Environment(AppModel.self) private var app
    @Environment(\.ground) private var ground
    @Environment(\.dynamicTypeSize) private var size
    let food: DayNutrition
    let target: NutritionTarget

    var body: some View {
        let t = app.t
        let left = t.energyLeft(food, target)
        let energy = food.amount(.energy)
        let goal = target.energyKcal?.doubleValue
        let spoken = "\(t.number(value: energy, decimals: 0)) \(goal.map { t.with(key: .ofTarget, first: t.kcal(value: $0)) } ?? t[.kcalEaten])"
        let large = size >= .xxLarge
        VStack(spacing: 8) {
            Ring(share: goal.map { energy / $0 } ?? 0, line: 30, track: ground.dark ? ground.panel : ground.sheet) {
                VStack(spacing: 0) {
                    Rolling(left.number)
                    Text(left.words).look(.label)
                    if goal != nil, !large { Quiet(spoken) }
                }
                .multilineTextAlignment(.center).minimumScaleFactor(0.6)
                .padding(44)
            }
            .containerRelativeFrame(.horizontal) { width, _ in min(width * 0.82, 300) }
            if goal != nil, large { Quiet(spoken).multilineTextAlignment(.center) }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 20)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(left.number) \(left.words), \(spoken)")
    }
}

private struct DaySheet: View {
    @Environment(AppModel.self) private var app
    @Environment(\.dismiss) private var dismiss
    @Environment(\.ground) private var ground
    let day: Day
    let onPick: (Day) -> Void

    var body: some View {
        DatePicker(app.t[.dateLabel], selection: Binding { day.date } set: {
            onPick(Day.from($0))
            dismiss()
        }, in: ...app.core.nutrition.lastPlanDay.date, displayedComponents: .date)
            .datePickerStyle(.graphical)
            .tint(ground.action)
            .padding()
            .presentationDetents([.medium, .large])
            .sheetLook(ground)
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
                Rows(list, id: \.food.code) { item in
                    Button {
                        app.core.nutrition.setBought(item: item, bought: !item.bought)
                        Feel.tick()
                    } label: {
                        HStack(spacing: 16) {
                            Tick(on: item.bought)
                            Line(label: item.food.name, value: "\(t.number(value: item.grams, decimals: 0)) g", note: item.food.brand).strikethrough(item.bought)
                        }
                        .contentShape(Rectangle())
                    }
                    .pressable()
                    .accessibilityAddTraits(item.bought ? .isSelected : [])
                }
            }
        }
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                if let list, list.contains(where: { !$0.bought }) { ShareLink(item: t.shoppingText(items: list)) { Label(t[.share], systemImage: "square.and.arrow.up") } }
            }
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
                    Quiet(t[.unknownExplained]).padding(.vertical, 8)
                    Rows(Nutrient.entries, id: \.self) { nutrient in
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
        let below: Bool
        let lowest: Int?
    }

    @Environment(AppModel.self) private var app
    @State private var data: Shown?

    var body: some View {
        let t = app.t
        Board(title: t[.targets]) {
            if let data {
                current(data)
                if !data.minor { ManualTarget(target: data.target, reasons: t.whyNotLower(proposal: data.proposal, lowest: data.lowest?.boxed), lowest: data.lowest).id(data.target) }
                Section {
                    CountStepper(title: t[.waterGoal], value: Int(data.target.waterMl), range: 500...6000, step: 250, unit: " ml") { app.core.profiles.setWaterGoal(millilitres: Int32($0)) }
                }
                if data.energy.count > 1 { Part(t.name(value: Nutrient.energy)) { chart(data).padding(.vertical, 8) } }
            }
        }
        .reads($data) { core in
            let today = core.today
            return Shown(
                target: core.profiles.target(), proposal: core.profiles.suggestedTarget(),
                minor: core.profiles.profile()?.ageBandOn(day: today).isMinor ?? true, energy: core.nutrition.trend(nutrient: .energy, from: today.shifted(-29), to: today),
                below: core.profiles.targetWarning() != nil, lowest: core.profiles.lowestAdvised()?.intValue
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
                if !target.manual { LabeledContent(t[.targetSuggested], value: t.name(value: target.aim)) }
                if data.below { BelowAdvice(reasons: t.whyNotLower(proposal: data.proposal, lowest: data.lowest?.boxed)) }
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
            title: t.name(value: Nutrient.energy), points: points, format: { t.kcal(value: $0) }, bars: true,
            reference: data.target.energyKcal.map { Reference(value: $0.doubleValue, label: t.with(key: .goalValue, first: t.number(value: $0.doubleValue, decimals: 0))) }
        )
    }
}

/// For a target that somebody set lower than the advice. It says so once and keeps the reasons at hand.
private struct BelowAdvice: View {
    @Environment(AppModel.self) private var app
    let reasons: [String]
    @State private var why = false

    var body: some View {
        let t = app.t
        VStack(alignment: .leading, spacing: 8) {
            Quiet(t[.belowAdvice])
            if why { ForEach(reasons, id: \.self) { Text($0).fixedSize(horizontal: false, vertical: true) } }
            Button(t[why ? .close : .insistTitle]) { withAnimation(.settle) { why.toggle() } }.flush().padding(.vertical, -6)
        }
    }
}

private struct ManualTarget: View {
    @Environment(AppModel.self) private var app
    let target: NutritionTarget
    /// What speaks against a goal that is lower than the advice, and the lowest one that is not.
    let reasons: [String]
    let lowest: Int?
    @State private var energy: String
    @State private var protein: String
    @State private var carbs: String
    @State private var fat: String
    @State private var problem: Targets.ManualProblem?
    @State private var warned = false

    init(target: NutritionTarget, reasons: [String], lowest: Int?) {
        self.target = target
        self.reasons = reasons
        self.lowest = lowest
        func text(_ value: KotlinInt?) -> String { value.map { "\($0)" } ?? "" }
        _energy = State(initialValue: text(target.energyKcal))
        _protein = State(initialValue: text(target.proteinG))
        _carbs = State(initialValue: text(target.carbsG))
        _fat = State(initialValue: text(target.fatG))
    }

    var body: some View {
        let t = app.t
        Part(t[.targetManual]) {
            NumberField(label: t.name(value: Nutrient.energy), text: $energy, unit: "kcal", whole: true, problem: problem.map { t.name(value: $0) }).onChange(of: energy) {
                problem = nil
                warned = false
            }
            NumberField(label: t.name(value: Nutrient.protein), text: $protein, unit: "g", whole: true)
            NumberField(label: t.name(value: Nutrient.carbs), text: $carbs, unit: "g", whole: true)
            NumberField(label: t.name(value: Nutrient.fat), text: $fat, unit: "g", whole: true)
            if problem?.mayInsist == true && warned { warning } else {
                Button(t[.save]) { save(Int(energy), insist: false) }.disabled(Int(energy) == nil)
                if problem?.mayInsist == true { Button(t[.insist]) { withAnimation(.settle) { warned = true } } }
            }
        }
    }

    /// The decision is theirs, but only after reading what speaks against it.
    private var warning: some View {
        let t = app.t
        return VStack(alignment: .leading, spacing: 10) {
            Text(t[.insistTitle]).look(.name).accessibilityAddTraits(.isHeader)
            ForEach(reasons, id: \.self) { Text($0).fixedSize(horizontal: false, vertical: true) }
            Flow {
                if let lowest { Button(t.with(key: .insistInstead, first: t.kcal(value: Double(lowest)))) { save(lowest, insist: false) }.filled() }
                Button(t.with(key: .insistConfirm, first: t.kcal(value: Double(Int(energy) ?? 0)))) { save(Int(energy), insist: true) }.soft()
            }
            .padding(.top, 4)
        }
        .padding(.vertical, 8)
    }

    private func save(_ energy: Int?, insist: Bool) {
        problem = app.core.profiles.setManualTarget(target: target.manual(energy: energy, protein: Int(protein), carbs: Int(carbs), fat: Int(fat)), insist: insist)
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
                Rows(own.recipes, id: \.id) { recipe in
                    Leads(.recipe(recipe.id), recipe.name, note: recipe.ingredients.map(\.food.name).joined(separator: ", "))
                }
                if !own.meals.isEmpty {
                    Heading(title: t[.savedMeals])
                    Rows(own.meals, id: \.id) { meal in
                        HStack(spacing: 12) {
                            Entry(title: meal.name, note: meal.items.map(\.food.name).joined(separator: ", "), leads: false)
                            IconButton(symbol: "trash", label: "\(t[.delete_]): \(meal.name)") { app.core.nutrition.deleteMeal(id: meal.id) }
                        }
                    }
                }
            }
        }
        .toolbar { ToolbarItem(placement: .topBarTrailing) { Button(t[.theNewRecipe], systemImage: "plus") { router.open(.recipe(nil)) } } }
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
        Board(title: t[id == nil ? .theNewRecipe : .edit]) {
            Words(t[.nameLabel], text: $name)
            Section {
                NumberField(label: t[.servings], text: $servings, problem: count == nil ? t[.checkNumber] : nil)
                NumberField(label: t[.cookedWeight], text: $cooked, unit: "g")
            }
            Part(t[.ingredients]) {
                ForEach(Array(ingredients.enumerated()), id: \.offset) { index, item in
                    Button { editing = index } label: { Line(label: item.food.name, value: "\(t.number(value: item.grams, decimals: 0)) g", note: item.food.brand) }.pressable()
                }
                Button(t[.addIngredient], systemImage: "plus") { adding = true }
            }
            if !ingredients.isEmpty, let count { portion(count) }
            if id != nil { Button(t[.delete_], role: .destructive) { deleting = true } }
        }
        .toolbar { ToolbarItem(placement: .confirmationAction) { Button(t[.save], action: save).disabled(name.trimmed.isEmpty || ingredients.isEmpty || count == nil) } }
        .sheet(isPresented: $adding) { FoodSearch(title: t[.addIngredient], action: t[.add]) { ingredients.append(Ingredient(food: $0, grams: $1)) } }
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
        return Part(t[.portion]) {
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
