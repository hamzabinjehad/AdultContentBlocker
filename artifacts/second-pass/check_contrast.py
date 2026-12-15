def rgb(value):
    value = value.lstrip("#")
    return tuple(int(value[i:i + 2], 16) / 255 for i in (0, 2, 4))


def luminance(value):
    return sum(weight * (channel / 12.92 if channel <= 0.04045 else ((channel + 0.055) / 1.055) ** 2.4)
               for weight, channel in zip((0.2126, 0.7152, 0.0722), rgb(value)))


def ratio(foreground, background):
    a, b = sorted((luminance(foreground), luminance(background)), reverse=True)
    return (a + 0.05) / (b + 0.05)


checks = {
    "Website availability on light card end": ("#a59d8d", "#1b1813"),
    "Website availability on dark card end": ("#a59d8d", "#14120e"),
    "iOS supporting text on sheet": ("#a29e96", "#17130d"),
    "Extension supporting text on card": ("#a29e96", "#141415"),
    "Extension visible action on card": ("#efd6a0", "#141415"),
}
for label, colors in checks.items():
    value = ratio(*colors)
    print(f"{label}: {value:.2f}:1 ({'PASS' if value >= 4.5 else 'FAIL'})")

# Android's S3Ink2 is #F5F1E9 at 0xBD / 255 over the #1B1B1D card.
alpha = 0xBD / 255
composite = tuple(round((alpha * f + (1 - alpha) * b) * 255)
                  for f, b in zip(rgb("#f5f1e9"), rgb("#1b1b1d")))
hex_composite = "#" + "".join(f"{channel:02x}" for channel in composite)
value = ratio(hex_composite, "#1b1b1d")
print(f"Android supporting text on card ({hex_composite}): {value:.2f}:1 ({'PASS' if value >= 4.5 else 'FAIL'})")
