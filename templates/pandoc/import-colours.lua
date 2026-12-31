--- Turns the markers an imported Word or OpenDocument text carries around its coloured words into what
--- the editor stores: `<span style="color: #rrggbb">` for a colour and
--- `<mark data-color="#rrggbb" style="background-color: #rrggbb">` for a highlight.
---
--- The importer writes them because Pandoc's readers drop colours. Before coloured text stands U+FDD0,
--- before highlighted text U+FDD3, each followed by the six digits of the colour and U+FDD1. After it
--- stands U+FDD2 or U+FDD4. Code cannot hold formatting, so the markers are taken out of it and the
--- words are kept.

local OPENED = "\u{FDD1}"
local DIGITS = "(%x%x%x%x%x%x)" .. OPENED

local OPENERS = {
  ["\u{FDD0}"] = '<span style="color: #%s">',
  ["\u{FDD3}"] = '<mark data-color="#%s" style="background-color: #%s">',
}

local CLOSERS = {
  ["\u{FDD2}"] = "</span>",
  ["\u{FDD4}"] = "</mark>",
}

local ANY = "\u{FDD0}"
local LEAD = ANY:sub(1, 2)
local MARKER = LEAD .. "[" .. "\x90-\x94" .. "]"

local function without_markers(text)
  return (text:gsub(MARKER .. DIGITS, ""):gsub(MARKER, ""))
end

function Str(el)
  local text = el.text
  local at = text:find(MARKER)
  if not at then return nil end
  local result, from = pandoc.Inlines{}, 1
  while at do
    if at > from then result:insert(pandoc.Str(text:sub(from, at - 1))) end
    local marker = text:sub(at, at + #ANY - 1)
    from = at + #marker
    local digits = OPENERS[marker] and text:match("^" .. DIGITS, from)
    if digits then
      result:insert(pandoc.RawInline("html", (OPENERS[marker]:gsub("%%s", digits))))
      from = from + #digits + #OPENED
    elseif CLOSERS[marker] then
      result:insert(pandoc.RawInline("html", CLOSERS[marker]))
    end
    at = text:find(MARKER, from)
  end
  if from <= #text then result:insert(pandoc.Str(text:sub(from))) end
  return result
end

function Code(el)
  el.text = without_markers(el.text)
  return el
end

function CodeBlock(el)
  el.text = without_markers(el.text)
  return el
end
