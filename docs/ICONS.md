# Icons

Every icon in the app is a Material Symbols path vendored in
`app/src/main/java/io/github/emilshain/ettle/ui/theme/Symbols.kt`. There is no
`material-icons-extended` dependency and no runtime fetch: the app works offline and ships on
F-Droid, so the paths travel inside the APK.

Call sites use `Symbols.Add`, `Symbols.StarFilled`, and so on, and get an `ImageVector` like any
Compose icon. Do not add a second icon set next to it.

## Where the paths come from

The catalog is Google's own, at
`https://fonts.google.com/metadata/icons?incomplete=true` (about 5.9 MB). The reply starts with a
line that is only `)]}'` (an XSSI guard). Remove that line, then parse the JSON: `icons[].name` is
the catalog name, `icons[].styles` says which sets include it.

The SVG for one glyph:

```
https://fonts.gstatic.com/s/i/short-term/release/materialsymbolsoutlined/<name>/<asset>/24px.svg
```

- family: `materialsymbolsoutlined`, `materialsymbolsrounded`, `materialsymbolssharp`. The app uses
  the outlined family only; a filled glyph is the same family with `fill1`.
- asset: `default`, `fill1` or `wght300`. One axis word only — joined names such as
  `fill1wght300` return 404.
- size: `20`, `24`, `40` or `48`. The app copies the 24px path.

Do not use the `asset_url_pattern` the catalog itself reports
(`/s/i/{family}/{icon}/v{version}/{asset}`): it returns 404 for Material Symbols. The
`short-term/release` address above is the one that works.

The SVG holds one `<path>` in a `0 -960 960 960` viewBox. `Symbols.symbol()` keeps a 960 × 960
viewport and moves the path down by 960 (`group(translationY = 960f)`), so the `d` attribute is
copied verbatim and nothing is re-drawn by hand.

## Names that differ

Material Icons and Material Symbols do not always use the same name:

| Compose / Material Icons | Material Symbols |
| --- | --- |
| `DeleteOutline` | `delete` |
| `StarBorder` | `star` |
| `FavoriteBorder` | `favorite` |
| `HelpOutline` | `help` |
| `MoreVert` | `more_vert` |

`delete_outline` exists only in Material Icons. The outlined delete in Material Symbols is
`delete`, and it keeps the two inner lines, so it is the glyph for a bin.

## Update an icon

1. Find its catalog name. The KDoc above each `val` in `Symbols.kt` records the catalog name it
   was taken from.
2. Fetch the SVG at the address above and copy the `d` attribute.
3. Replace that `val`'s `pathData` string. Change nothing else.
4. Build and look at a screen that shows the icon.

Outlined glyphs use `default`; filled ones use `fill1` and the `...Filled` property name.
Direction-aware glyphs (back, forward, list, help, keyboard arrow) pass `autoMirror = true`.

## Add an icon

Add a `val` next to the others:

```kotlin
/** `new_icon` (outlined). */
val NewIcon: ImageVector by lazy {
    symbol(name = "NewIcon", pathData = "<d attribute>")
}
```

then import `io.github.emilshain.ettle.ui.theme.Symbols` at the call site and use
`Symbols.NewIcon` where `Icons.Outlined.NewIcon` used to be.

## Check

```sh
./gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest -Dspliit.skipLive=true
```

Material Symbols are Apache-2.0, so they keep the F-Droid dependency rule in
[`FDROID.md`](FDROID.md).
