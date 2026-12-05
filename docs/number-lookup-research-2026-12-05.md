# Number identity, directory lookup, and spam research

Research date: December 5, 2026. Scope: an Android VoIP.ms messaging app, with particular attention to Canadian and US numbers. This document distinguishes verified provider capabilities from proposed integration work. No Truecaller contract, credentials, paid plan, or production lookup was obtained during this research.

## Product decision

A portrait tap should open one useful contact sheet: the number, the user's contact name, a quick name field when needed, attributed online information, and clearly identified external directory actions. Contact identity and spam reputation should remain separate. A directory listing can suggest a business or person; it cannot prove that a message is legitimate. An unknown number is not automatically spam, and an empty lookup is not a clean bill of health.

The user's saved name takes precedence. Online names are suggestions, with their source visible, rather than silent replacements. Device metadata, carrier information, directory matches, and community spam reports answer different questions and should retain that distinction in the interface.

The immediate approach is a combined contact sheet, cached provider results, and region-appropriate external lookup actions. Existing user-provided lookup accounts, including Telnyx, remain selectable. The change does not introduce a Truecaller API key, an embedded shared credential, or an automatic Truecaller data import.

## Truecaller: three products that must not be confused

### Verification SDK

Truecaller's public developer SDK is a consent-based verification and sign-in product. It can return the profile of the person authenticating to an app. It is not a public reverse-directory interface for arbitrary SMS senders. See the [developer FAQ](https://docs.truecaller.com/truecaller-sdk/faqs/general) and [developer portal](https://developer.truecaller.com/).

The live [documentation index](https://docs.truecaller.com/truecaller-sdk/llms.txt) lists Android OAuth SDK 3.3.0. Its [profile endpoint](https://docs.truecaller.com/truecaller-sdk/android/latest-oauth-sdk-3.3.0/integration-steps/integrating-with-your-backend/fetching-user-profile) is `GET https://oauth-account-noneu.truecaller.com/v1/userinfo`, authenticated with the consenting user's bearer token. Returned attributes depend on granted scopes. There is no arbitrary sender-number parameter in that documented request. Adding this SDK would therefore not populate names and portraits for everyone in the message inbox.

### Consumer reverse lookup

The [consumer lookup website](https://www.truecaller.com/reverse-phone-number-lookup) offers names where available, general location, line type, and spam/community information. Viewing results can require sign-in. The [support article about website limits](https://support.truecaller.com/support/solutions/articles/81000392556-error-while-searching-for-numbers-website-search-) confirms limited searches within a 24-hour period without specifying a universal quota.

This supports an external “Look up on Truecaller” action. It does not establish permission or an API contract for copying results into this app. The reliable fallback is to copy the normalized number and open the provider's public lookup page. A completed browser action must not be presented as a successful in-app API lookup. No supported Android search deep-link contract was established by this research.

### Enterprise Number Intelligence

Truecaller has a current enterprise Number Intelligence offering. Its [technical explanation](https://docs.truecaller.com/truecaller-for-business/truecaller-for-business/number-intelligence/how-does-number-intelligence-work) describes transforming community feedback about calls, messages, and spam into anonymized behavioral and intent signals. Its [privacy explanation](https://docs.truecaller.com/truecaller-for-business/truecaller-for-business/number-intelligence/how-does-number-intelligence-adhere-to-regulations-and-privacy-laws) says that personally identifying or sensitive information is not shared.

Consequently, Number Intelligence must not be advertised as a verified source of arbitrary callers' names, photographs, or residential addresses. Its documented [use cases](https://docs.truecaller.com/truecaller-for-business/truecaller-for-business/number-intelligence/what-can-i-use-number-intelligence-for) concern risk, onboarding, profile enhancement, and contactability. [Bulk enrichment](https://docs.truecaller.com/truecaller-for-business/truecaller-for-business/number-intelligence/bulk-enrichment/how-is-bulk-enrichment-helpful-for-me) exists, but its public description does not establish the schema, commercial entitlement, or consumer-app display rights needed here.

## Licensing, historical documentation, and uncertainty

Truecaller's [2013 API announcement](https://www.truecaller.com/blog/news/truecaller-releases-api) described reverse-number lookup and spam scores for selected partners. It is evidence of a historical partner offering, not proof that an equivalent open API is currently available.

The current [Terms of Service](https://www.truecaller.com/terms-of-service), effective November 10, 2025, require written approval and a separate license for incorporating the service into another application; they also prohibit automated scraping. The linked [API License Addendum](https://www.truecaller.com/api-license-addendum) addresses confidential credentials, restrictions on redistribution, and deletion of API-derived data after termination. Its revision date is December 2013, so a new integration needs current agreed terms rather than assumptions based on old documentation.

No public arbitrary-number endpoint, current per-lookup price, Canadian match rate, guaranteed field coverage, cache entitlement, or rate-limit contract was verified. Search-indexed developer notices describe commercial verification from April 2026, while an older FAQ still calls the SDK free. Avoid promises of a free, unlimited Truecaller API. Verification pricing would not itself settle reverse-lookup access.

## Directory choices and Canadian relevance

| Source | Appropriate role | Interface treatment |
| --- | --- | --- |
| [YellowPages.ca](https://www.yellowpages.ca/search/reverse.html) | Canadian business-directory search | External business lookup; not a spam verdict |
| [Canada411](https://www.canada411.ca/search/reverse.html) | Canadian people and reverse-phone directory | External residential-directory lookup; a missing listing proves nothing about risk |
| [Whitepages](https://www.whitepages.com/) | US-oriented directory and reverse-phone search | External lookup for applicable US numbers; not the default Canadian directory |
| [Truecaller](https://www.truecaller.com/reverse-phone-number-lookup) | Consumer identity and community spam lookup | External search unless a separate authorized integration is established |
| Existing configured API providers | Structured results available under the user's own provider account | Keep source attribution, entitlement errors, and field limitations visible |

Canada411 explicitly exposes separate person and business searches, including reverse-phone entry points. Directory websites are user-facing resources, not evidence of an available free embedding API. Their present public interfaces are sufficient for copy-and-open actions. The [Yellow Pages terms](https://corporate.yp.ca/terms-of-use-agreement) restrict automated extraction and republication while permitting qualifying ordinary links. Automatic retrieval, caching, and redistribution need an actual provider contract and documented interface.

Whitepages does have [current official API documentation](https://github.com/whitepages/docs), whose overview specifies US-only people/property data and variable record coverage. This research did not establish a usable endpoint contract or consumer-app redistribution license; do not describe Whitepages as a verified Canadian API provider.

Normalize numbers using numbering metadata and the applicable region. Do not classify every `+1` number as American: Canadian numbers share that calling code. Short codes, malformed values, and alphanumeric senders need explicit unsupported handling instead of guessed international numbers. Carrier/range-allocation information should retain its own label rather than being promoted to a subscriber identity.

## Structured-provider recommendation

For Canadian identity enrichment, first make the existing Telnyx integration dependable. Its [Number Lookup documentation](https://developers.telnyx.com/docs/identity/number-lookup) explicitly supports `type=caller-identity` for US and Canadian numbers, returning a name, postal address, and confidence score when available. Standard CNAM and enhanced caller name are documented as US-only. Canadian lookup requires account enablement; otherwise an eligible-looking request can return HTTP 422. Treat that as provider access/coverage information rather than assuming the number is malformed.

Telnyx's identity confidence range is 50–90 and measures supporting signal strength, not probability. A value of 70 must not become “70% accurate” or “70% safe.” Its datasets are billed separately, so retain deliberate source selection and check current account pricing before enabling broad automatic queries. Successful identity lookup also does not supply a general spam verdict. Other configured providers should follow their own documented region, entitlement, and display limitations.

## Retrieval and presentation rules

1. Open local contact information immediately. Network work must not delay reading messages or saving a name.
2. Keep the saved contact name and provider-reported name distinct. Offer deliberate use of a suggested name instead of overwriting local data.
3. Show the source and lookup time beside online facts. Label a cached result and distinguish it from a new retrieval.
4. Distinguish successful matches, no match, unsupported region, unavailable service, missing access, and quota limits. Do not invent a numeric risk score from a provider's categorical response.
5. Deduplicate simultaneous requests for the same number, source, and credential scope. Bound concurrency, timeouts, memory, and retries; cancellation of one sheet should not corrupt another sheet's result.
6. Keep lookup requests narrowly scoped to the selected number. Do not upload message content or the address book to enrich a number. Treat external directory actions as a user-directed transfer to that provider.
7. Keep credentials out of logs and source control. A future shared commercial integration should protect provider secrets in its authorized backend, rather than distributing them in an APK.

## Requirements before automatic Truecaller enrichment

Request a specific agreement for inbound SMS sender lookup in a third-party consumer Android application. Confirm Canadian and US coverage, supported number types, available identity and spam fields, rate limits, fees, error semantics, and data freshness. Obtain explicit permission for end-user display, retention, cache duration, deletion, and any onward transfer.

Only then implement an adapter against the supplied authenticated schema, with representative response fixtures and explicit unavailable states. Until those requirements are established, the accurate shipped capability is an improved contact sheet with existing configured providers and external directory searches—not automatic Truecaller identification for every number.
