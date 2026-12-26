import CadansCore
import SwiftUI

/// The menu in an answer of Coach, one day at a time. `onChange` hears about everything that somebody changes in it.
struct MenuBlock: View {
    @Environment(AppModel.self) private var app
    @Environment(Router.self) private var router
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var menu: WeekMenu
    @State private var picked = 0
    let onChange: (WeekMenu) -> Void

    init(menu: WeekMenu, onChange: @escaping (WeekMenu) -> Void) {
        _menu = State(initialValue: menu)
        self.onChange = onChange
    }

    var body: some View {
        let t = app.t
        let menus = app.core.menus
        let open = menu.added.isEmpty
        let day = menu.days[picked]
        VStack(alignment: .leading, spacing: 10) {
            Segments(items: Array(menu.days.indices), selected: picked, name: { t.weekdayShort(day: menu.days[$0].day) }) { picked = $0 }
            HStack {
                Text(t.with(key: .dateWithWeekday, first: t.weekday(day: day.day).capitalizedFirst, second: t.date(day: day.day))).look(.name).accessibilityAddTraits(.isHeader)
                Spacer()
                if (try? app.core.profiles.target())?.energyKcal != nil { Quiet(t.kcal(value: day.energyKcal)) }
            }
            ForEach(Array(day.meals.enumerated()), id: \.offset) { index, meal in
                HStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: 2) {
                        Quiet(meal.fixed ? "\(t.name(value: meal.meal)) · \(t[.menuFixed])" : t.name(value: meal.meal))
                        Text(meal.idea.name).look(.name).fixedSize(horizontal: false, vertical: true)
                        Quiet(t.about(idea: meal.idea))
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    if open && !meal.fixed {
                        IconButton(symbol: "arrow.triangle.2.circlepath", label: "\(t[.menuSwap]): \(meal.idea.name)") {
                            Feel.tick()
                            show(menus.swap(menu: menu, day: day.day, index: Int32(index)))
                        }
                    }
                }
                .padding(.vertical, 4)
            }
            if !open { Text(t[.menuAdded]).fixedSize(horizontal: false, vertical: true) }
            Flow(spacing: 8) {
                if menu.full || !open {
                    Button(t[.shoppingList]) { router.open(.shopping) }.filled()
                } else {
                    Button(t[.menuPlan]) {
                        Feel.done()
                        show(menus.plan(menu: menu))
                    }
                    .filled()
                }
                if !open {
                    Button(t[.menuUndo]) { show(menus.undo(menu: menu)) }.soft()
                } else if !menu.full {
                    Button(t[.menuOther]) { show(menus.other(menu: menu)) }.soft()
                }
            }
            .padding(.top, 4)
        }
    }

    private func show(_ new: WeekMenu) {
        withAnimation(still ? nil : .settle) { menu = new }
        onChange(new)
    }
}
