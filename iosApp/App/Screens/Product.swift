import CadansCore
import SwiftUI

/// Everything about one product, and questions about it.
struct ProductScreen: View {
    private enum Portion: Identifiable {
        case today, tomorrow
        var id: Self { self }
    }

    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    let code: String
    @State private var found: ProductFound?
    @State private var looking = true
    @State private var card: ProductCard?
    @State private var wishes: FoodWishes?
    @State private var perPortion = false
    @State private var portion: Portion?
    @State private var added: Portion?
    @State private var creating = false
    @State private var online = false

    var body: some View {
        let t = app.t
        Page(title: found?.product?.food.name ?? t[.scanProduct]) {
            if let product = found?.product {
                Quiet([product.food.brand, product.quantity].compactMap { $0 }.joined(separator: " · ")).padding(.top, -8).padding(.bottom, 14)
                if let card { verdict(card) }
                buttons(product, t)
                internet(t)
                AskCoach(product: product)
                values(product, t)
                if let facts = product.facts { label(facts, product, t) }
                source(product, t)
            } else if looking {
                HStack(spacing: 12) {
                    ProgressView()
                    Quiet(t[.productLoading])
                }
                .accessibilityElement(children: .combine)
            } else {
                nothing(t)
            }
        }
        .task { await look() }
        .reads($wishes) { try $0.products.wishes() }
        .onChange(of: wishes) { judge() }
        .sheet(item: $portion) { day in
            if let product = found?.product {
                PortionSheet(food: product.food, initial: product.portion, action: t[day == .today ? .productToday : .productTomorrow]) { grams in
                    let date = day == .today ? app.core.today : app.core.today.shifted(1)
                    _ = app.core.nutrition.log(food: product.food, grams: grams, meal: app.core.nutrition.mealNow(), day: date)
                    Feel.done()
                    added = day
                }
            }
        }
        .sheet(isPresented: $creating) {
            FoodForm(title: t[.createFood], barcode: code, full: true, start: found?.product?.food ?? app.core.products.nameOnly(code: code)) { made in
                _ = app.create(made)
                Task { await look() }
            }
        }
    }

    private func look() async {
        looking = true
        online = app.core.products.online
        if found == nil, let known = app.core.products.known(code: code) { found = ProductFound(lookup: .found, product: known) }
        judge()
        if let answer = try? await app.core.products.find(code: code) { withAnimation(.settle) { found = answer } }
        looking = false
        judge()
    }

    private func judge() { card = found?.product.map { app.core.talk.product.card(product: $0) } }

    /// The colour changes when there is something in it that this person does not eat, and the text says so too.
    private func verdict(_ card: ProductCard) -> some View {
        Slab(hue: card.warning ? .blush : .health) {
            Headline(card.title, .headline)
            ForEach(card.lines, id: \.self) { Text($0).fixedSize(horizontal: false, vertical: true) }
        }
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier("verdict")
    }

    private func buttons(_ product: Product, _ t: Texts) -> some View {
        Flow {
            Button(t[added == .today ? .productAdded : .productToday]) { portion = .today }.filled()
            Button(t[added == .tomorrow ? .productAdded : .productTomorrow]) { portion = .tomorrow }.soft()
        }
        .padding(.vertical, 14)
    }

    @ViewBuilder
    private func internet(_ t: Texts) -> some View {
        if !online {
            AskOnline {
                app.core.products.online = true
                Task { await look() }
            }
        } else if looking {
            HStack(spacing: 12) {
                ProgressView()
                Quiet(t[.productLoading])
            }
            .accessibilityElement(children: .combine)
        } else if found?.lookup == .partly {
            Quiet(t[.productOffline])
            Button(t[.retry]) { Task { await look() } }.flush()
        }
    }

    @ViewBuilder
    private func values(_ product: Product, _ t: Texts) -> some View {
        let lines = t.productValues(product: product, portion: perPortion)
        Block(title: t[.productValues]) {
            if lines.isEmpty {
                Quiet(t[.productNoValues])
                Button(t[.createFood]) { creating = true }.soft().padding(.top, 8)
            } else {
                Segments(items: [false, true], selected: perPortion) { $0 ? t.perPortion(product: product) : t[product.liquid ? .per100ml : .per100g] } pick: { perPortion = $0 }
                    .padding(.bottom, 6)
                rows(lines)
            }
        }
    }

    @ViewBuilder
    private func label(_ facts: ProductFacts, _ product: Product, _ t: Texts) -> some View {
        Block(title: t[.productIngredients]) {
            if let list = facts.ingredients { Text(list).textSelection(.enabled).fixedSize(horizontal: false, vertical: true) } else { Quiet(t[.productNoIngredients]) }
        }
        Block(title: t[.productAllergens]) { rows(t.productAllergens(facts: facts)) }
        if facts.ingredients != nil || !facts.additives.isEmpty {
            Block(title: t[.productAdditives]) {
                if facts.additives.isEmpty { Quiet(t[.productAdditivesNone]) }
                ForEach(facts.additives, id: \.self) { Text($0).padding(.vertical, 4) }
            }
        }
        let scores = t.productScores(facts: facts)
        if !scores.isEmpty { Block(title: t[.productScores]) { rows(scores) } }
        let fit = t.productFit(facts: facts)
        if !fit.isEmpty { Block(title: t[.productFit]) { rows(fit) } }
        Block(title: t[.productMore]) { rows(t.productMore(product: product)) }
    }

    private func rows(_ lines: [ProductLine]) -> some View {
        VStack(alignment: .leading, spacing: 0) { ForEach(lines, id: \.label) { Line(label: $0.label, value: $0.value, note: $0.note) } }
    }

    @ViewBuilder
    private func source(_ product: Product, _ t: Texts) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            if let wishes { Leads(.avoid, t[.avoidTitle], note: t.wishes(wishes: wishes)) }
            Quiet(t[.productFrom]).padding(.top, 14)
            if let changed = product.facts?.changedAtMs { Quiet(t.with(key: .productChanged, first: t.dateLong(day: app.core.dayOf(epochMs: changed.int64Value)))) }
        }
        .padding(.top, 20)
    }

    @ViewBuilder
    private func nothing(_ t: Texts) -> some View {
        if online {
            let failed = found?.lookup == .failed
            EmptyNote(title: failed ? nil : t[.productUnknown], text: failed ? t[.productNowhere] : "\(t[.productUnknownBody]) (\(code))", action: t[failed ? .retry : .createFood]) {
                if failed { Task { await look() } } else { creating = true }
            }
        } else {
            EmptyNote(title: t[.productUnknown], text: "\(t[.productUnknownBody]) (\(code))", action: t[.createFood]) { creating = true }
            internet(t)
        }
    }
}

/// Nothing leaves the phone before somebody chose that.
struct AskOnline: View {
    @Environment(AppModel.self) private var app
    let onYes: () -> Void

    var body: some View {
        Panel {
            Text(app.t[.productOnlineTitle]).look(.title)
            Text(app.t[.productOnlineBody]).fixedSize(horizontal: false, vertical: true)
            Button(app.t[.productOnlineYes], action: onYes).filled().padding(.top, 6)
        }
    }
}

/// What somebody does not eat, for the coach.
struct AvoidScreen: View {
    @Environment(AppModel.self) private var app
    @State private var wishes: FoodWishes?

    var body: some View {
        let t = app.t
        Board(title: t[.avoidTitle]) {
            if let wishes {
                Section {
                    Segments(items: Diet.entries, selected: wishes.diet) { t.name(value: $0) } pick: { save(wishes.avoids, $0) }.plainRow()
                } header: { Quiet(t[.avoidBody]).textCase(nil).padding(.bottom, 8) }
                Part(title: t[.productAllergens]) {
                    ForEach(Allergen.entries, id: \.self) { allergen in
                        Toggle(t.name(value: allergen), isOn: Binding { wishes.avoids.contains(allergen) } set: { on in
                            save(on ? wishes.avoids.union([allergen]) : wishes.avoids.subtracting([allergen]), wishes.diet)
                        })
                    }
                } foot: { Text(t[.productFrom]) }
            }
        }
        .reads($wishes) { try $0.products.wishes() }
    }

    private func save(_ avoids: Set<Allergen>, _ diet: Diet) { app.core.products.saveWishes(avoids: avoids, diet: diet) }
}
