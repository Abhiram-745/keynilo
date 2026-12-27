# The list of reported websites

`build_list.py` makes `android/app/src/main/assets/bad_sites.bin`, which `detect/KnownSites.kt` reads. Run it before a release:

    python3 tools/links/build_list.py

The names come from [Phishing.Database](https://github.com/Phishing-Database/Phishing.Database) (MIT licence, shown in the app under Licences). Every name that is
also among the million most visited sites of [Tranco](https://tranco-list.eu) is taken out, because lists like this one hold mistakes: on
27 December 2026, amazon.ie, apkpure.com and mercadolibre.cl were on it.

Fake websites come and go within days, so the list is out of date soon after it is made. The rules in `detect/LinkInspector.kt` do not
depend on it.

## Every day

`.github/workflows/scam-list.yml` makes the list each morning and puts it on the release `scam-list`. Phones that check links, web pages or
messages fetch it (`detect/FreshSites.kt`): daily on Wi-Fi, weekly on mobile data. They keep the old one if the new one is broken. Everybody downloads
the same file, so nothing about a person or a link goes out.

GitHub stops scheduled jobs in a public repository after 60 days without any activity. It sends an email first, and one click starts them again.

## Measured on 27 December 2026

- The rules by themselves, before the last names were added to them, stopped 26 of the million most visited sites, 6 of those among the
  first 100,000. Some of the 26 look like scams themselves.
- Of the 393,387 names on the original list, the rules catch 10,831 without the list. So a fake website that is not on the list and does not use a known name
  usually gets through.
