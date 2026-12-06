colors = {
    "Red": 0xFFD32F2F,
    "Blue": 0xFF1976D2,
    "Yellow": 0xFFFBC02D,
    "Purple": 0xFF7B1FA2,
    "DeepOrange": 0xFFE64A19,
    "Teal": 0xFF00796B,
    "BlueGrey": 0xFF455A64,
    "Pink": 0xFFE91E63,
    "Indigo": 0xFF3F51B5,
    "LightBlue": 0xFF03A9F4,
    "Cyan": 0xFF00BCD4,
    "Green": 0xFF4CAF50,
    "LightGreen": 0xFF8BC34A,
    "Lime": 0xFFCDDC39,
    "Amber": 0xFFFFC107,
    "Orange": 0xFFFF9800,
    "Brown": 0xFF795548,
    "Grey": 0xFF9E9E9E,
    "NeonGreen": 0xFF39FF14,
    "NeonPink": 0xFFFF00FF,
    "PastelPurple": 0xFFB39DDB,
    "PastelPink": 0xFFF48FB1,
    "PastelBlue": 0xFF90CAF9
}

# Generate themes.xml
xml_out = ""
for name, color in colors.items():
    if name in ["Red", "Blue", "Yellow", "Purple", "DeepOrange", "Teal", "BlueGrey"]:
        continue
    
    # Calculate a darker variant (simple logic: subtract 0x22 from RGB)
    r = (color >> 16) & 0xFF
    g = (color >> 8) & 0xFF
    b = color & 0xFF
    dr = max(0, r - 34)
    dg = max(0, g - 34)
    db = max(0, b - 34)
    variant = (0xFF << 24) | (dr << 16) | (dg << 8) | db
    
    xml_out += f'''    <style name="Theme.BesiTua.{name}" parent="Theme.BesiTua">
        <item name="colorPrimary">#{color & 0xFFFFFF:06X}</item>
        <item name="colorPrimaryVariant">#{variant & 0xFFFFFF:06X}</item>
        <item name="android:statusBarColor">#{color & 0xFFFFFF:06X}</item>
    </style>\n'''

with open("themes_append.txt", "w") as f:
    f.write(xml_out)

# Generate MainActivity.kt when branch
main_out = ""
for name, color in colors.items():
    main_out += f"                    0x{color:08X}L -> R.style.Theme_BesiTua_{name}\n"

with open("main_when.txt", "w") as f:
    f.write(main_out)

# Generate ThemePickerView list
compose_out = ""
for name, color in colors.items():
    compose_out += f"    0x{color:08X}L to Color(0x{color:08X}), // {name}\n"

with open("compose_list.txt", "w") as f:
    f.write(compose_out)
