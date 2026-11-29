# Mosques & musollahs — adding places (v2 Prompt 14)

The finder is fully offline (owner decision 2026-11-29: no server, no INTERNET). Places live in
`content/places.json` and ship with app updates.

## Rules (CLAUDE.md #4 spirit: never invent)
- Add a place only from a source Deen Hustle may use (with permission or an open licence), or from a user
  suggestion you have checked in person or with the venue.
- Every entry needs `source` (where the details came from) and `verifiedOn` (YYYY-MM-DD).
- Mosques: imported 2026-11-29 from the owner's own Humble Halal directory (humblehalal.com/mosques), 69 of 70 (see CHANGELOG). Re-import when the site improves (street addresses/postcodes for 54 entries).
- data.gov.sg has no mosque/musollah location dataset (checked 2026-11-29, all 5,611 datasets). MUIS's mosque
  directory or SLA OneMap themes may be usable with permission or under their terms — check before copying.
- Coordinates must be inside Singapore; ids are lowercase-kebab and unique. `PlacesTest` / `PlacesUiTest`
  validate the bundled file in CI, so a bad entry fails the build.

## Entry format
```json
{
  "id": "example-musollah-level-3",
  "name": "…",
  "kind": "MUSOLLAH",
  "lat": 1.2840, "lon": 103.8510,
  "address": "…",
  "directions": "Level 3, next to the nursing room",
  "access": "Mall opening hours",
  "facilities": ["WUDU", "WOMEN", "WHEELCHAIR"],
  "source": "Owner visit",
  "verifiedOn": "2026-12-01"
}
```

## Suggestions
"Suggest a place" / "Report a change" open the user's email app (if `submitEmail` is set in places.json) or the
share sheet. Set `submitEmail` once the support address exists (also a TODO in `privacy-policy.md`).
