# Errors and recovery
Initial timeout fixture returned usage_unavailable rather than budget_exhausted. Corrected precedence and record possible unreported usage on interrupted metered sessions. Missing agent executable is a genuine start blocker, not a reason to manufacture sessions. Direct terminal GitHub access failed DNS resolution. Fixture subprocesses are not real agent sessions.

Page 19–21 combined editing attempt did not commit: first attempt stopped at a JavaScript interpolation error, second tool invocation was blocked. Main head was rechecked and remained at 0c8e688ba72cf70b2ec5c4a3ff4a622e8e612160. No change to the queued acceptance status.

Page 30 first source assembly stopped at JavaScript interpolation of Kotlin strings; rebuilt with concatenation and committed. Page 39 first source assembly stopped at an absent Swift state anchor; inspected actual source and committed the revised patch. No failed attempt updated main.

Pages 42–46 source inspection found a missing Calendar import, ambiguous filtered-review availability label, and split Android rating/queue writes; corrected import/label and made Android review rating, activity and queue update atomic. iOS separate writes remain an interruption-consistency gap. No builds or device tests performed by request.

Page 58 initial patch assembly failed before creating any tree due to a mismatched file index for Android native-preference migration; rebuilt with the correct file mapping and successfully advanced main.
