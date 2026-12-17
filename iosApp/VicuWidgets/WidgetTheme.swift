import SwiftUI

extension Color {
    /// A #RRGGBB colour from the app's palette.
    init(hex: String) {
        let value = UInt64(hex.trimmingCharacters(in: CharacterSet(charactersIn: "#")), radix: 16) ?? 0
        self.init(
            red: Double((value >> 16) & 0xFF) / 255,
            green: Double((value >> 8) & 0xFF) / 255,
            blue: Double(value & 0xFF) / 255
        )
    }
}

/// The colours a widget draws with: the app's Vicu palette for the current appearance, or the
/// system's own until the app has written one.
struct WidgetColors {
    let background: Color
    let onSurface: Color
    let onSurfaceVariant: Color
    let primary: Color
    let onPrimary: Color
    let outline: Color
    let overdue: Color
    let done: Color
    let priorities: [Color]
    let priorityRims: [Color]

    init(_ palette: WidgetPalette?) {
        guard let palette else {
            background = Color(.systemBackground)
            onSurface = .primary
            onSurfaceVariant = .secondary
            primary = .accentColor
            onPrimary = .white
            outline = Color(.tertiaryLabel)
            overdue = .red
            done = .green
            priorities = [.yellow, .orange, .orange, .red, .red]
            priorityRims = priorities
            return
        }
        background = Color(hex: palette.background)
        onSurface = Color(hex: palette.onSurface)
        onSurfaceVariant = Color(hex: palette.onSurfaceVariant)
        primary = Color(hex: palette.primary)
        onPrimary = Color(hex: palette.onPrimary)
        outline = Color(hex: palette.outline)
        overdue = Color(hex: palette.overdue)
        done = Color(hex: palette.done)
        priorities = palette.priorities.map(Color.init(hex:))
        priorityRims = palette.priorityRims?.map(Color.init(hex:)) ?? priorities
    }

    func priority(_ value: Int) -> Color {
        priorities.indices.contains(value - 1) ? priorities[value - 1] : onSurfaceVariant
    }

    func priorityRim(_ value: Int) -> Color {
        priorityRims.indices.contains(value - 1) ? priorityRims[value - 1] : priority(value)
    }
}

/// The palettes of both appearances, picked by the widget's colour scheme.
struct WidgetPalettes {
    let light: WidgetPalette?
    let dark: WidgetPalette?

    init(_ catalog: WidgetCatalog?) {
        light = catalog?.light
        dark = catalog?.dark
    }

    func colors(_ scheme: ColorScheme) -> WidgetColors {
        WidgetColors(scheme == .dark ? dark : light)
    }
}

/// The priority mark of the design system (section 3): a dot of one size in the colour of the level,
/// with its edge drawn inside it. No priority leaves its place empty, so a date beside it never moves.
struct PriorityMark: View {
    let priority: Int
    let colors: WidgetColors

    var body: some View {
        if priority > 0 {
            Circle()
                .fill(colors.priority(priority))
                .overlay(Circle().strokeBorder(colors.priorityRim(priority), lineWidth: 1))
                .frame(width: 8, height: 8)
                .frame(width: 10)
                .accessibilityElement()
                .accessibilityLabel(Self.names[min(priority, 4) - 1])
        } else {
            Color.clear
                .frame(width: 10, height: 8)
                .accessibilityHidden(true)
        }
    }

    static let names = ["Low priority", "Medium priority", "High priority", "Urgent priority"]
}
