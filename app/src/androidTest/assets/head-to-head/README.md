# Saved head-to-head fixture

`legacy-doubles.archive` is the app's `saved-head-to-head` file from commit
[`5cd543e`](https://github.com/eshref/TableTennisAz/commit/5cd543e5b0715a62351c498b4f7abe66513c2053).
The four-player form saved Xəyal Həşimli / Firdovsi Kərimov against Vaqif
Babayev / Şakir Qədirov using `publishHistoricalDoubles` with the shard
refresh date set to 26 March 2026. To regenerate it at that revision, copy
the file from the app's files directory after
`HeadToHeadWorkflowTest.historicalDoublesRequireTheSelectedProfilesOnTheirExactSides`
completes the comparison with that date.

The installed journey starts with this archive and completes a second
doubles comparison through the pair pickers. The offline restart reopens
both comparisons and checks their original refresh dates.
