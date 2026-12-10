#let data = json("data.json")

#set page(
  paper: "a4",
  margin: 2cm,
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

// --- Page 1: Title + Table of Contents ---

// Header with logo and station name
#if data.hasLogo and data.stationName != "" [
  #align(center)[
    #grid(
      columns: (auto, auto),
      column-gutter: 0.5em,
      align: (right + horizon, left + horizon),
      image(data.logoFile, height: 1.5cm),
      text(size: 12pt, weight: "bold")[#data.stationName],
    )
  ]
  #v(0.3em)
] else if data.hasLogo [
  #align(center)[#image(data.logoFile, height: 1.5cm)]
  #v(0.3em)
] else if data.stationName != "" [
  #align(center)[#text(size: 12pt, weight: "bold")[#data.stationName]]
  #v(0.3em)
]

#align(center)[
  #text(size: 16pt, weight: "bold")[Jahresbericht]
]

#v(0.3em)

#align(center)[
  #text(size: 10pt, fill: luma(100))[
    #data.from – #data.to · #data.filterLabel#if data.billing [ · Betreuerschlüssel #data.childrenPerCaregiver:1, erste Gruppe #data.firstGroupCaregivers]
  ]
]

#v(2em)

#outline(indent: 1em, depth: 1)

// --- Page 2: Year Summary ---

#pagebreak()

= Jahresübersicht
#v(0.3em)

#table(
  columns: if data.billing { (1fr, auto, auto, auto) } else { (1fr, auto, auto) },
  stroke: 0.5pt + luma(180),
  inset: 5pt,
  align: if data.billing { (left, center, right, right) } else { (left, center, right) },
  table.header(
    ..if data.billing { ([*Name*], [*Termine*], [*Stunden*], [*Abrechenbar*]) } else { ([*Name*], [*Termine*], [*Stunden*]) },
  ),
  ..for member in data.members {
    if data.billing { (member.name, str(member.presentCount), member.totalHours, member.billableHours) } else { (member.name, str(member.presentCount), member.totalHours) }
  }
)

// --- Pages 3+: One page per month ---

#for ms in data.monthlySummaries [
  #pagebreak()

  = Monatsbericht #ms.month
  #v(0.5em)

  #table(
    columns: if data.billing { (1fr, auto, auto, auto) } else { (1fr, auto, auto) },
    stroke: 0.5pt + luma(180),
    inset: 5pt,
    align: if data.billing { (left, center, right, right) } else { (left, center, right) },
    table.header(
      ..if data.billing { ([*Name*], [*Termine*], [*Stunden*], [*Abrechenbar*]) } else { ([*Name*], [*Termine*], [*Stunden*]) },
    ),
    ..for member in ms.members {
      if data.billing { (member.name, str(member.presentCount), member.totalHours, member.billableHours) } else { (member.name, str(member.presentCount), member.totalHours) }
    }
  )

  #for session in ms.sessions [
    #v(0.5em)
    #text(size: 9pt, weight: "bold")[#session.title]
    #h(0.5em)
    #text(size: 8pt, fill: luma(100))[#if session.endDate == "" [#session.date · #session.startTime – #session.endTime] else [#session.date #session.startTime – #session.endDate #session.endTime]#if session.countedHours != "" [ · gewertet als #session.countedHours Std.]]
    #v(0.1em)
    #text(size: 8pt)[Teilnehmer: #session.presentCount#if data.billing [ · Kinder: #session.children · Betreuer abrechenbar: #session.billableCaregivers]]
    #if session.participants != "" [
      #v(0.1em)
      #text(size: 8pt)[Kinder: #session.participants]
    ]
    #v(0.2em)

    #table(
      columns: if data.billing { (1fr, auto, auto, auto, auto) } else { (1fr, auto, auto, auto) },
      stroke: 0.5pt + luma(180),
      inset: 4pt,
      align: if data.billing { (left, center, center, right, right) } else { (left, center, center, right) },
      table.header(
        ..if data.billing { ([*Name*], [*Von*], [*Bis*], [*Std.*], [*Abrechenbar*]) } else { ([*Name*], [*Von*], [*Bis*], [*Std.*]) },
      ),
      ..for entry in session.entries {
        let name = [#entry.name#if entry.extra != "" [ #text(size: 7pt, fill: luma(100))[(#entry.extra)]]]
        if data.billing { (name, entry.checkIn, entry.checkOut, entry.hours, entry.billableHours) } else { (name, entry.checkIn, entry.checkOut, entry.hours) }
      }
    )
  ]
]
