#let data = json("data.json")

#set page(
  paper: "a4",
  margin: (top: 2.4cm, bottom: 1.6cm, x: 1.8cm),
  header: [
    #grid(
      columns: (auto, 1fr),
      column-gutter: 0.8em,
      align: (left + horizon, left + horizon),
      if data.hasLogo [ #image(data.logoFile, height: 1.1cm) ] else [],
      text(size: 11pt, weight: "bold")[#data.stationName],
    )
    #v(-0.4em)
    #line(length: 100%, stroke: 0.4pt + luma(180))
  ],
  footer: context {
    let page-num = here().page()
    let page-total = counter(page).final().first()
    align(center)[
      #text(size: 7pt, fill: luma(150))[
        Erstellt von #data.generatedBy am #data.generatedAt · Seite #page-num von #page-total#if data.at("showInstanceUrl", default: true) [ · #link(data.baseUrl)[#data.baseUrl]]
      ]
    ]
  },
)
#set text(font: "Liberation Sans", size: 9pt)

#let money-table(columns, header, rows) = table(
  columns: columns,
  stroke: 0.5pt + luma(180),
  inset: 5pt,
  align: (col, row) => if col == 0 { left + horizon } else { right + horizon },
  ..header.map(cell => table.cell(fill: luma(230))[*#cell*]),
  ..rows.flatten(),
)

#align(center)[
  #text(size: 14pt, weight: "bold")[Jahresbericht #data.year]
  #v(0.1em)
  #text(size: 11pt)[#data.accountName]
  #if data.holderName != "" [ #text(size: 10pt, fill: luma(100))[ · #data.holderName] ]
  #if data.iban != "" [ \ #text(size: 9pt, fill: luma(100))[IBAN #data.iban] ]
  \ #text(size: 9pt, fill: luma(100))[#data.from bis #data.until]
]

#v(0.6em)

#if data.closed [
  #text(fill: rgb("#2e7d32"))[Abgeschlossen am #data.closedAt#if data.closedBy != "" [ von #data.closedBy]#if data.counted != "" [ · gezählter Stand #data.counted]]
] else [
  #block(fill: rgb("#fff4e5"), inset: 6pt, radius: 3pt, width: 100%)[*Entwurf: Dieses Geschäftsjahr ist noch nicht abgeschlossen. Die Zahlen können sich noch ändern.*]
]

#v(0.6em)
#text(size: 11pt, weight: "bold")[Kontostand]
#v(0.2em)
#money-table(
  (1fr, auto),
  ("Posten", "Betrag"),
  (
    ([Stand zu Beginn], [#data.opening]),
    ([Einnahmen], [#data.income]),
    ([Ausgaben], [#data.expense]),
    ([Umbuchungen (Saldo)], [#data.transfers]),
    ([*Stand zum Ende*], [*#data.closing*]),
  ),
)

#v(0.6em)
#text(size: 11pt, weight: "bold")[Einnahmen und Ausgaben nach Kategorie]
#v(0.2em)
#if data.categories.len() == 0 [
  #text(fill: luma(100))[Keine Buchungen mit Kategorie.]
] else [
  #money-table(
    (1fr, auto, auto),
    ("Kategorie", "Einnahmen", "Ausgaben"),
    data.categories.map(row => ([#row.name], [#row.income], [#row.expense])),
  )
]

#v(0.6em)
#text(size: 11pt, weight: "bold")[Budget und Ist]
#v(0.2em)
#if data.budgets.len() == 0 [
  #text(fill: luma(100))[Für dieses Konto sind in diesem Jahr keine Budgets geplant.]
] else [
  #money-table(
    (1fr, auto, auto, auto, auto),
    ("Budget", "Art", "Geplant", "Ist", "Offen"),
    data.budgets.map(row => ([#row.name], [#if row.side == "INCOME" [Einnahmen] else [Ausgaben]], [#row.planned], [#row.used], [#row.left])),
  )
]

#v(0.6em)
#text(size: 11pt, weight: "bold")[Buchungen]
#v(0.2em)
#if data.bookings.len() == 0 [
  #text(fill: luma(100))[Keine Buchungen in diesem Jahr.]
] else [
  #table(
    columns: (auto, auto, auto, 1fr, 1fr, auto),
    stroke: 0.5pt + luma(180),
    inset: 4pt,
    align: (col, row) => if col == 5 { right + horizon } else { left + horizon },
    ..("Nummer", "Datum", "Kategorie", "Von oder an", "Zweck", "Betrag").map(cell => table.cell(fill: luma(230))[*#cell*]),
    ..data.bookings.map(row => (
      [#row.number#if row.voucher [ \*]],
      [#row.day],
      [#row.category],
      [#row.party],
      [#row.purpose],
      [#row.amount],
    )).flatten(),
  )
  #v(0.2em)
  #text(size: 8pt, fill: luma(100))[\* Zu dieser Buchung gehört eine bezahlte Rechnung; ihre Datei liegt im ZIP unter der Buchungsnummer.]
]

#if data.changes.len() > 0 [
  #v(0.6em)
  #text(size: 11pt, weight: "bold")[Änderungen]
  #v(0.2em)
  #text(size: 8pt, fill: luma(100))[Buchungen dieses Jahres, die nach ihrem Buchungstag gelöscht oder geändert wurden.]
  #v(0.2em)
  #table(
    columns: (auto, auto, auto, auto, 1fr),
    stroke: 0.5pt + luma(180),
    inset: 4pt,
    align: left + horizon,
    ..("Nummer", "Buchungstag", "Änderung", "Wann und von wem", "Was").map(cell => table.cell(fill: luma(230))[*#cell*]),
    ..data.changes.map(row => (
      [#row.number],
      [#row.day],
      [#row.action],
      [#row.when \ #row.by],
      [#row.what],
    )).flatten(),
  )
]
