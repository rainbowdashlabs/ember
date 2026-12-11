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

#let balance-table(sums) = money-table(
  (1fr, auto),
  ("Posten", "Betrag"),
  (
    ([Stand zu Beginn], [#sums.opening]),
    ([Einnahmen], [#sums.income]),
    ([Ausgaben], [#sums.expense]),
    ([Umbuchungen (Saldo)], [#sums.transfers]),
    ([*Stand zum Ende*], [*#sums.closing*]),
  ),
)

#align(center)[
  #text(size: 14pt, weight: "bold")[Jahresbericht #data.year]
  #v(0.1em)
  #text(size: 11pt)[#data.holderName]
  \ #text(size: 9pt, fill: luma(100))[#data.from bis #data.until]
]

#v(0.6em)
#if data.provisional [
  #block(fill: rgb("#fff4e5"), inset: 6pt, radius: 3pt, width: 100%)[*Vorläufig: Nicht jedes Konto hat dieses Geschäftsjahr abgeschlossen. Die Zahlen der als vorläufig markierten Abschnitte können sich noch ändern.*]
  #v(0.6em)
]

#text(size: 11pt, weight: "bold")[Summen des Kontoinhabers]
#v(0.2em)
#balance-table(data.totals)

#for section in data.sections [
  #v(0.8em)
  #text(size: 11pt, weight: "bold")[#section.title]
  #if section.provisional [ #text(fill: rgb("#b26a00"))[ · vorläufig] ] else [ #text(fill: rgb("#2e7d32"))[ · abgeschlossen] ]
  #if section.funds != "" [ \ #text(size: 9pt, fill: luma(100))[Töpfe: #section.funds] ]
  #if section.iban != "" [ \ #text(size: 9pt, fill: luma(100))[IBAN #section.iban] ]
  #v(0.2em)
  #balance-table(section)
  #v(0.3em)
  #if section.categories.len() == 0 [
    #text(fill: luma(100))[Keine Buchungen mit Kategorie.]
  ] else [
    #money-table(
      (1fr, auto, auto),
      ("Kategorie", "Einnahmen", "Ausgaben"),
      section.categories.map(row => ([#row.name], [#row.income], [#row.expense])),
    )
  ]
]

#if data.changes.len() > 0 [
  #v(0.8em)
  #text(size: 11pt, weight: "bold")[Änderungen]
  #v(0.2em)
  #text(size: 8pt, fill: luma(100))[Buchungen dieses Jahres, die nach ihrem Buchungstag gelöscht oder geändert wurden.]
  #v(0.2em)
  #table(
    columns: (auto, auto, auto, auto, auto, 1fr),
    stroke: 0.5pt + luma(180),
    inset: 4pt,
    align: left + horizon,
    ..("Abschnitt", "Nummer", "Buchungstag", "Änderung", "Wann und von wem", "Was").map(cell => table.cell(fill: luma(230))[*#cell*]),
    ..data.changes.map(row => (
      [#row.section],
      [#row.number],
      [#row.day],
      [#row.action],
      [#row.when \ #row.by],
      [#row.what],
    )).flatten(),
  )
]
