import SwiftUI
import shared

/// Home's clock, digital or analog as chosen in Profile › Settings. Updates every second.
struct HomeClockView: View {
    let style: ClockStyle

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { timeline in
            let date = timeline.date
            VStack(spacing: 6) {
                if style == ClockStyle.analog {
                    AnalogClockFace(date: date)
                        .frame(width: 168, height: 168)
                } else {
                    HStack(alignment: .lastTextBaseline, spacing: 4) {
                        Text(date.formatted(date: .omitted, time: .shortened))
                            .font(.system(size: 48, weight: .regular, design: .rounded))
                            .monospacedDigit()
                            .foregroundColor(AppColors.onSurface)
                        Text(String(format: ":%02d", Calendar.current.component(.second, from: date)))
                            .font(.title3.monospacedDigit())
                            .foregroundColor(AppColors.onSurfaceVariant)
                    }
                }
                Text(date.formatted(.dateTime.weekday(.wide).day().month(.wide)))
                    .font(.subheadline)
                    .foregroundColor(AppColors.onSurfaceVariant)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 20)
            .overlay(RoundedRectangle(cornerRadius: 16).stroke(AppColors.outline.opacity(0.5), lineWidth: 1))
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("Time \(date.formatted(date: .omitted, time: .shortened)), \(date.formatted(date: .complete, time: .omitted))")
        }
    }
}

private struct AnalogClockFace: View {
    let date: Date

    var body: some View {
        Canvas { context, size in
            let radius = min(size.width, size.height) / 2
            let center = CGPoint(x: size.width / 2, y: size.height / 2)
            let parts = Calendar.current.dateComponents([.hour, .minute, .second], from: date)
            let seconds = Double(parts.second ?? 0)
            let minutes = Double(parts.minute ?? 0) + seconds / 60
            let hours = Double((parts.hour ?? 0) % 12) + minutes / 60

            context.stroke(
                Path(ellipseIn: CGRect(x: 1.5, y: 1.5, width: size.width - 3, height: size.height - 3)),
                with: .color(AppColors.outline),
                lineWidth: 3
            )
            // Hour marks, longer at 12, 3, 6 and 9
            for mark in 0..<12 {
                let length: CGFloat = mark % 3 == 0 ? 14 : 7
                let angle = Double(mark) * .pi / 6
                var tick = Path()
                tick.move(to: point(center, radius - 6, angle))
                tick.addLine(to: point(center, radius - 6 - length, angle))
                context.stroke(tick, with: .color(AppColors.outline), style: StrokeStyle(lineWidth: 3, lineCap: .round))
            }
            hand(&context, center, length: radius * 0.5, angle: hours * .pi / 6, width: 6, color: AppColors.onSurface)
            hand(&context, center, length: radius * 0.75, angle: minutes * .pi / 30, width: 4, color: AppColors.onSurface)
            hand(&context, center, length: radius * 0.85, angle: seconds * .pi / 30, width: 2, color: AppColors.primary)
            context.fill(Path(ellipseIn: CGRect(x: center.x - 5, y: center.y - 5, width: 10, height: 10)), with: .color(AppColors.primary))
        }
    }

    /// A point at [distance] from [center], [angle] radians clockwise from 12 o'clock.
    private func point(_ center: CGPoint, _ distance: CGFloat, _ angle: Double) -> CGPoint {
        CGPoint(x: center.x + distance * CGFloat(sin(angle)), y: center.y - distance * CGFloat(cos(angle)))
    }

    private func hand(_ context: inout GraphicsContext, _ center: CGPoint, length: CGFloat, angle: Double, width: CGFloat, color: Color) {
        var path = Path()
        path.move(to: center)
        path.addLine(to: point(center, length, angle))
        context.stroke(path, with: .color(color), style: StrokeStyle(lineWidth: width, lineCap: .round))
    }
}
