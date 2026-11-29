# Deen Hustle Plus — Play Console setup and release checks (v2 Prompt 12)

## Principle
Everything core stays free: MUIS times, adhan, qibla, tracker, widgets, Ramadan mode. Plus only unlocks
the features in `PlusFeature`: Calendar guard (Prompt 13, built), Hustle blocks and Wear OS (Prompts 16, 17, still to build).
The paywall appears only in place of those features (`PlusLockedCard`) and on the Plus screen (More → Deen Hustle Plus).

## Products to create in Play Console (IDs must match `PlusProducts`)
| Product | Type | ID | Notes |
|---|---|---|---|
| Plus subscription | Subscription | `deen_hustle_plus` | Two auto-renewing base plans: `monthly` (1 month) and `yearly` (1 year). |
| Plus lifetime | One-time product (non-consumable) | `deen_hustle_plus_lifetime` | |

Prices: **owner decision** — set in Play Console (SGD + other markets). The app never hard-codes a price; it shows
Play's formatted price. Offers/trials are ignored by the app for now (it buys the base plan only).

## How it works
- On every app start and after each purchase the app asks Play what the account owns, acknowledges new purchases
  (Play refunds unacknowledged ones after 3 days) and caches the result on the phone.
- No Play (offline, no Play Store): the cache stands — lifetime for good, a subscription for 30 days since Play last confirmed it.
- Pending purchases (e.g. pay-at-store) unlock Plus only once Play reports them PURCHASED.
- Refunds/cancellations: the next start that reaches Play removes Plus.
- No server, no receipt validation: a determined user could fake the local cache. Accepted for a supporter tier;
  revisit if Plus ever gates something costly.

## Supporter prompts
Card at the bottom of Today: at most 3 in any 365 days, at least 60 days apart, never in the first 14 days, never to
Plus members, never while Alarm Health needs attention, and "Don't ask again" stops them for good.

## Network
Play Billing declares INTERNET for Google's diagnostics library; the app removes it (see `release-audit.md`).

## Before release (internal track)
- [ ] Products above exist and are active; license testers added.
- [ ] Buy monthly, yearly and lifetime with a test account: Plus unlocks, purchase is acknowledged (no refund after 3 days).
- [ ] Restore on a second device / after reinstall.
- [ ] Cancel the test subscription: Plus disappears after expiry on the next start.
- [ ] All of the above with the INTERNET permission removed (the shipped configuration).
- [ ] Data Safety re-checked (`play-data-safety.md`); store listing declares "Contains in-app purchases" (automatic).
