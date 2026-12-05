# Publish the head-to-head index on GitHub Pages

Üz-üzə checks the published match history page by page on each phone. That
search took about five minutes for a reported singles matchup and
doubles matchup. Publish a prebuilt index daily on the project's GitHub Pages
site so Android can fetch the portion it needs for each matchup.

Build the index from published player histories, tournament results, individual
games within team fixtures, and duels. Use website profile IDs to verify the
players on each side and match IDs to count each result once. Show the last
successful source refresh in Üz-üzə. The completed list and **Qələbə sayı**
cover the published history as of that refresh. Newly published results and
corrections appear after the next successful refresh.

The [Head-to-head indexes workflow](../../.github/workflows/head-to-head-index.yml)
builds both indexes daily at 04:17 in Asia/Baku and can be dispatched manually.
As soon as the complete refresh succeeds, the
[shared Pages workflow](../../.github/workflows/publish-pages.yml) publishes
both indexes together alongside the current live tournament catalogue.
Tournament scans carry the latest published pair forward. A failed refresh
or a retry with an older pair leaves both live indexes and their source
refresh timestamp in place.

## Publish the doubles pair directory with the indexes

[Issue #168](https://github.com/eshref/TableTennisAz/issues/168) publishes verified
historical pairs and lists them alphabetically. When the directory is unavailable,
the four-player entry can reopen saved comparisons. Offline pair selection is
planned in [#170](https://github.com/eshref/TableTennisAz/issues/170).

Build one directory from the Doubles ranking and the verified doubles sides in
the daily match index. Identify each pair by its two website player profile IDs,
regardless of teammate order. This lets Android offer historical pairs and reuse
the Doubles ranking's name matching while filtering a single downloaded list.

Show ranked pairs in published position order, followed by unranked pairs
alphabetically. The daily build sends the verified historical pairs and the
ranking observation to Pages staging. Staging uses the latest successful ranking
observation from the build or the live directory. If the ranking fails to refresh,
the new match indexes can still publish with the previous observation. Before the
first successful ranking observation, list the pairs from match history
alphabetically. Record the ranking observation date separately from the match
refresh date so a ranking outage can leave the order stale while new results
still appear. Tournament catalogue publications carry the directory forward with
the indexes.

When Android cannot fetch the index, show the latest completed result saved for
the same matchup with its original source refresh date. If there is no saved
result for that matchup, show **Axtarış tamamlanmadı** and **Yenidən cəhd et**.
When offline, singles autocomplete uses saved players and the doubles pickers
use the pairs from saved completed comparisons. Matchups saved before the
switch to pair selection can still be reopened after an app restart.

The acceptance target is five seconds from **Axtar** to the final **Qələbə sayı**
on a normal connection, including a first search after a fresh install. Measure
it for Əşrəf Səfərov against Etibar Yunusov and for Elçin Mustafayev / Erhan
Əliyev against Xəyal Həşimli / Əlixan Əlizadə.
