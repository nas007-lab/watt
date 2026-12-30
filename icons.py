"""Regenerate Watt's two-digit monochrome Android status icons (no dependencies)."""
from pathlib import Path
src = Path(__file__).parent / "app/src/main/res"
# Segments a..g, clockwise from the top, then the short centre stroke.
sets = ["abcdef", "bc", "abdeg", "abcdg", "bcfg", "acdfg", "acdefg", "abc", "abcdefg", "abcdfg"]
def digit(x, number):
    # The single upright for 1 is centred when alone or on the right.
    if number == "1":
        return f"M{x+1.6},4.6l2.4,-2v18.7M{x+1.2},21.3h5.6"
    parts = dict(a=f"M{x+0.5},2.7h7", b=f"M{x+8},3.3v7.9", c=f"M{x+8},12.8v7.9", d=f"M{x+0.5},21.3h7", e=f"M{x},12.8v7.9",f=f"M{x},3.3v7.9", g=f"M{x+0.5},12h7")
    return "".join(parts[s] for s in sets[int(number)])
def icon(name, path):
    return (src / ("drawable/" + name + ".xml")).write_text(f'''<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:fillColor="#00000000" android:strokeColor="#FFFFFFFF" android:strokeWidth="2.85" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{path}"/>
</vector>
''')
names=[]
for i in range(100):
    s = str(i)
    path = digit(8,s) if i < 10 else digit(2,s[0]) + digit(14,s[1])
    name=f"watts_{i}"
    icon(name,path)
    names.append("        <item>@drawable/" + name + "</item>")
icon("under_one", "M10,6L2,12L10,18" + digit(14,"1"))
(src / "values/icons.xml").write_text('<resources>\n    <array name="watt_icons">\n' + '\n'.join(names) + '\n    </array>\n</resources>\n')
