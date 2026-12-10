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
        Made by #data.generatedBy on #data.generatedAt · Page #page-num of #page-total#if data.at("showInstanceUrl", default: true) [ · #link(data.baseUrl)[#data.baseUrl]]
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
  #text(size: 14pt, weight: "bold")[Year report #data.year]
  #v(0.1em)
  #text(size: 11pt)[#data.accountName]
  #if data.holderName != "" [ #text(size: 10pt, fill: luma(100))[ · #data.holderName] ]
  #if data.iban != "" [ \ #text(size: 9pt, fill: luma(100))[IBAN #data.iban] ]
  \ #text(size: 9pt, fill: luma(100))[#data.from to #data.until]
]

#v(0.6em)

#if data.closed [
  #text(fill: rgb("#2e7d32"))[Closed on #data.closedAt#if data.closedBy != "" [ by #data.closedBy]#if data.counted != "" [ · counted balance #data.counted]]
] else [
  #block(fill: rgb("#fff4e5"), inset: 6pt, radius: 3pt, width: 100%)[*Draft: this financial year is not closed yet. The figures may still change.*]
]

#v(0.6em)
#text(size: 11pt, weight: "bold")[Balance]
#v(0.2em)
#money-table(
  (1fr, auto),
  ("Item", "Amount"),
  (
    ([Balance at the start], [#data.opening]),
    ([Income], [#data.income]),
    ([Spending], [#data.expense]),
    ([Transfers (net)], [#data.transfers]),
    ([*Balance at the end*], [*#data.closing*]),
  ),
)

#v(0.6em)
#text(size: 11pt, weight: "bold")[Income and spending by category]
#v(0.2em)
#if data.categories.len() == 0 [
  #text(fill: luma(100))[No bookings with a category.]
] else [
  #money-table(
    (1fr, auto, auto),
    ("Category", "Income", "Spending"),
    data.categories.map(row => ([#row.name], [#row.income], [#row.expense])),
  )
]

#v(0.6em)
#text(size: 11pt, weight: "bold")[Budget and actual]
#v(0.2em)
#if data.budgets.len() == 0 [
  #text(fill: luma(100))[No budgets are planned for this account in this year.]
] else [
  #money-table(
    (1fr, auto, auto, auto, auto),
    ("Budget", "Side", "Planned", "Actual", "Open"),
    data.budgets.map(row => ([#row.name], [#if row.side == "INCOME" [Income] else [Spending]], [#row.planned], [#row.used], [#row.left])),
  )
]

#v(0.6em)
#text(size: 11pt, weight: "bold")[Bookings]
#v(0.2em)
#if data.bookings.len() == 0 [
  #text(fill: luma(100))[No bookings in this year.]
] else [
  #table(
    columns: (auto, auto, auto, 1fr, 1fr, auto),
    stroke: 0.5pt + luma(180),
    inset: 4pt,
    align: (col, row) => if col == 5 { right + horizon } else { left + horizon },
    ..("Number", "Date", "Category", "From or to", "Purpose", "Amount").map(cell => table.cell(fill: luma(230))[*#cell*]),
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
  #text(size: 8pt, fill: luma(100))[\* A paid invoice belongs to this booking; its file is in the ZIP under the booking number.]
]

#if data.changes.len() > 0 [
  #v(0.6em)
  #text(size: 11pt, weight: "bold")[Changes]
  #v(0.2em)
  #text(size: 8pt, fill: luma(100))[Bookings of this year deleted or changed after the day they were booked on.]
  #v(0.2em)
  #table(
    columns: (auto, auto, auto, auto, 1fr),
    stroke: 0.5pt + luma(180),
    inset: 4pt,
    align: left + horizon,
    ..("Number", "Booked on", "Change", "When and by whom", "What").map(cell => table.cell(fill: luma(230))[*#cell*]),
    ..data.changes.map(row => (
      [#row.number],
      [#row.day],
      [#row.action],
      [#row.when \ #row.by],
      [#row.what],
    )).flatten(),
  )
]
