#let data = json("data.json")
#let solved = data.withAnswers

#let tick(checked) = if checked {
  box(stroke: 0.5pt, width: 10pt, height: 10pt, align(center)[x])
} else {
  box(stroke: 0.5pt, width: 10pt, height: 10pt)
}
#let blank(width) = box(width: width, stroke: (bottom: 0.5pt))[]
#let hint(body) = text(size: 9pt, fill: gray, body)

#let body-choice(b) = for option in b.options {
  let correct = solved and option.correct
  [#tick(correct) #h(4pt) #if correct { strong(option.text) } else { option.text }]
  parbreak()
}

#let body-true-false(b) = {
  let marked(value, label) = {
    let chosen = solved and b.correct == value
    [#tick(chosen) #h(4pt) #if chosen { strong(label) } else { label }]
  }
  [#marked(true, "Wahr") #h(16pt) #marked(false, "Falsch")]
  parbreak()
}

#let body-free-answer(b) = if solved {
  if b.answers.len() > 0 {
    [*Mögliche Antworten:*]
    list(..b.answers)
  }
} else {
  v(8pt)
  for _ in range(b.lines) {
    line(length: 100%, stroke: 0.5pt)
    v(16pt)
  }
}

#let gapped-text(parts) = {
  for part in parts {
    if not part.gap {
      part.text
    } else if solved {
      if part.number == none { strong(part.text) } else { strong(part.text + " (" + str(part.number) + ")") }
    } else {
      blank(part.width * 1cm)
    }
  }
  parbreak()
}

#let body-gaps(b) = if solved {
  if b.parts.len() > 0 {
    gapped-text(b.parts)
  } else if b.answers.len() > 0 {
    [*Lücken:* #b.answers.join(", ")]
    parbreak()
  }
} else {
  if b.words.len() > 0 {
    rect(fill: luma(240), radius: 4pt, inset: 8pt, text(size: 9pt)[
      *Wörter:* #b.words.enumerate().map(((i, word)) => [(#(i + 1)) #word]).join([ #h(8pt) | #h(8pt) ])
    ])
  }
  if b.parts.len() > 0 {
    gapped-text(b.parts)
  } else if b.words.len() == 0 {
    for i in range(1, b.gapCount + 1) {
      [Lücke #i: #blank(60%)]
      parbreak()
    }
  }
}

#let body-connect(b) = if solved {
  list(..b.pairs.map(pair => [#pair.left → #pair.right]))
  if b.distractors.len() > 0 [*Passt zu nichts:* #b.distractors.join(", ")]
} else {
  let rows = calc.max(b.left.len(), b.right.len())
  let entry(side, row) = if row < side.len() [#side.at(row).text] else []
  grid(
    columns: (auto, 4cm, auto),
    row-gutter: 14pt,
    column-gutter: 6pt,
    [*Links*], [], [*Rechts*],
    ..range(rows).map(row => (entry(b.left, row), [], entry(b.right, row))).flatten(),
  )
}

#let body-ordering(b) = if solved {
  enum(..b.items)
} else {
  for item in b.items {
    [#tick(false) #h(4pt) #item]
    parbreak()
  }
}

#let body-image-text(b) = if solved {
  [*Antwort:* #b.answer]
  parbreak()
} else {
  v(8pt)
  line(length: 100%, stroke: 0.5pt)
  v(12pt)
  line(length: 100%, stroke: 0.5pt)
}

#let body-enumeration(b) = if solved {
  strong[Mögliche Antworten (#b.requiredCount gefragt):]
  enum(..b.answers)
  if b.ordered { hint[Reihenfolge ist relevant.] }
} else {
  if b.ordered {
    hint[Reihenfolge beachten!]
    parbreak()
  }
  v(4pt)
  for i in range(1, b.requiredCount + 1) {
    [#(str(i) + ".") #blank(1fr)]
    v(12pt)
  }
}

#let marker(n, fill: white) = box(
  width: 14pt, height: 14pt, radius: 7pt, fill: fill, stroke: 1pt,
  align(center + horizon, text(size: 8pt, weight: "bold")[#n]),
)

#let labelled-picture(img, b) = context {
  let natural = measure(image(img))
  let width = calc.min(12cm, 16cm * (natural.width / natural.height))
  let pic = image(img, width: width)
  let size = measure(pic)
  box(width: size.width, height: size.height, {
    pic
    for m in b.marks {
      place(top + left, dx: m.x * size.width - 7pt, dy: m.y * size.height - 7pt, marker(m.number))
    }
    for a in b.areas {
      place(
        top + left,
        dx: (a.x - a.rx) * size.width,
        dy: (a.y - a.ry) * size.height,
        ellipse(width: 2 * a.rx * size.width, height: 2 * a.ry * size.height, stroke: 1.5pt),
      )
      place(top + left, dx: a.x * size.width - 7pt, dy: a.y * size.height - 7pt, box(fill: white, inset: 1pt, radius: 2pt)[#marker(a.number, fill: luma(230)) #text(size: 8pt)[#a.text]])
    }
  })
}

#let body-image-label(b, img) = {
  if img != none {
    labelled-picture(img, b)
    parbreak()
  } else {
    hint[Kein Bild hinterlegt]
    parbreak()
  }
  if b.zones and not solved {
    hint[Kreise die Stelle ein und schreibe die Nummer des Begriffs daneben.]
    parbreak()
  }
  strong[Begriffe:]
  parbreak()
  for term in b.terms {
    if solved and not b.zones {
      if term.marker != none [Stelle #term.marker: #term.text] else [#term.text (#hint[bleibt übrig])]
    } else if b.zones {
      [(#term.number) #term.text]
    } else {
      [(#term.number) #term.text #h(1fr) Stelle: #blank(1.2cm)]
    }
    parbreak()
  }
}

#let body-image-match(b) = {
  grid(
    columns: (1fr, 1fr, 1fr),
    column-gutter: 10pt,
    row-gutter: 12pt,
    ..b.pictures.map(p => block(breakable: false)[
      #strong[Bild #p.letter]
      #parbreak()
      #if p.file != none [#image(p.file, width: 100%)] else [#hint[Kein Bild hinterlegt]]
      #parbreak()
      #if solved [#p.term] else [Nr. #blank(1.2cm)]
    ]),
  )
  v(8pt)
  strong[Begriffe:]
  parbreak()
  for term in b.terms [(#term.number) #term.text #h(12pt)]
}

#let body(b) = {
  if b.kind == "choice" { body-choice(b) }
  else if b.kind == "trueFalse" { body-true-false(b) }
  else if b.kind == "freeAnswer" { body-free-answer(b) }
  else if b.kind == "gaps" { body-gaps(b) }
  else if b.kind == "connect" { body-connect(b) }
  else if b.kind == "ordering" { body-ordering(b) }
  else if b.kind == "imageText" { body-image-text(b) }
  else if b.kind == "imageMatch" { body-image-match(b) }
  else if b.kind == "enumeration" { body-enumeration(b) }
}

#let sheet-title = if solved [#data.title - Lösungen] else [#data.title]

#let sheet-code = state("sheet-code", none)

#set document(title: data.title)
#set page(
  paper: "a4",
  margin: (top: 2.5cm, bottom: 2cm, left: 2cm, right: 2cm),
  header: context {
    let starts = query(<sheet-start>).filter(start => start.location().page() == here().page())
    let code = if starts.len() > 0 { starts.first().value } else { sheet-code.get() }
    align(right)[#sheet-title#if code != none [ · Bogen #code]]
  },
  footer: context align(center)[#counter(page).display()],
)
#set text(font: "Liberation Sans", size: 11pt, lang: "de")
#set par(justify: true)

#let sheet-head(sheet) = if solved [
  #heading(level: 1)[#sheet-title]
  #align(right)[*Gesamt: #sheet.totalPoints Punkte*]
] else [
  #heading(level: 1)[#sheet-title]
  #grid(
    columns: (1fr, 1fr, auto),
    gutter: 12pt,
    if sheet.at("name", default: none) != none [*Name:* #sheet.name] else [*Name:* #blank(1fr)],
    [*Datum:* #blank(1fr)],
    [*Gesamt:* #h(4pt) #blank(1cm) \/ #(sheet.totalPoints)P],
  )
]

#let practical-plan = {
  let plan = data.at("practical", default: none)
  if plan != none [
    #block(stroke: 0.5pt + gray, inset: 8pt, radius: 3pt, width: 100%)[
      *Praktischer Teil:* #plan.run am #plan.date
      #for stop in plan.stops [
        \ #stop.section: #hint[#if stop.examiners.len() > 0 [Prüfung bei #stop.examiners.join(", ")] else [Noch niemand zum Prüfen eingeteilt]]
      ]
    ]
  ]
}

#let render-sheet(sheet) = [
  #if sheet.at("code", default: none) != none [
    #grid(
      columns: (1fr, auto),
      gutter: 12pt,
      align: (left + bottom, right + top),
      sheet-head(sheet),
      box(width: 2.6cm, align(center)[
        #image(sheet.qr, width: 2.4cm)
        #text(size: 9pt, weight: "bold")[Bogen #sheet.code]
      ]),
    )
  ] else [
    #sheet-head(sheet)
  ]

  #practical-plan

  #for section in sheet.sections [
    #heading(level: 2)[#section.title #h(1fr) #hint[#section.points Punkte]]

    #for question in section.questions [
      #block(breakable: false)[
        #table(
          columns: (1fr, auto),
          stroke: none,
          inset: 0pt,
          [#strong(str(question.number) + ".") #question.title],
          if solved [#hint[#(question.points)P]] else [#blank(0.8cm) #text(size: 9pt)[\/ #(question.points)P]],
        )

        #if question.description != "" [
          #hint(question.description)

        ]
        #if question.image != none and question.body.kind != "imageLabel" [
          #image(question.image, width: 40%)

        ]
        #if question.body.kind == "imageLabel" { body-image-label(question.body, question.image) } else { body(question.body) }
      ]

    ]

    #if not solved [
      #align(right)[#text(size: 10pt)[*Abschnitt:* #blank(1cm) *\/* *#section.points Punkte*]]

    ]
  ]
]

#let sheets = data.at("sheets", default: (data,))
#for (index, sheet) in sheets.enumerate() [
  #sheet-code.update(sheet.at("code", default: none))
  #if index > 0 [#pagebreak()]
  #counter(page).update(1)
  #metadata(sheet.at("code", default: none)) <sheet-start>
  #render-sheet(sheet)
]
