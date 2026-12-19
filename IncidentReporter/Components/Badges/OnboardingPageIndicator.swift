import SwiftUI

/// Animated capsule-expanding page indicator for multi-step onboarding flows.
struct OnboardingPageIndicator: View {
    let pageCount: Int
    let currentIndex: Int
    var activeColor: Color = HavnTheme.brand

    var body: some View {
        HStack(spacing: 8) {
            ForEach(0..<pageCount, id: \.self) { index in
                Capsule()
                    .fill(index == currentIndex ? activeColor : Color.secondary.opacity(0.28))
                    .frame(width: index == currentIndex ? 24 : 8, height: 8)
                    .animation(.snappy(duration: 0.25), value: currentIndex)
            }
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text("Step \(currentIndex + 1) of \(pageCount)"))
    }
}

#Preview {
    VStack(spacing: 16) {
        OnboardingPageIndicator(pageCount: 5, currentIndex: 0)
        OnboardingPageIndicator(pageCount: 5, currentIndex: 2, activeColor: HavnTheme.safe)
        OnboardingPageIndicator(pageCount: 5, currentIndex: 4, activeColor: HavnTheme.partner)
    }
    .padding()
}
