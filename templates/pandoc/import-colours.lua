--- Turns the markers an imported OpenDocument text carries around its coloured words into the spans
--- the editor stores colours as, `<span style="color: #rrggbb">`.
---
--- The importer writes U+FDD0, the six digits of the colour and U+FDD1 before coloured text and U+FDD2
--- after it, because Pandoc's OpenDocument reader drops colours.

local OPEN, OPENED, CLOSE = "\u{FDD0}", "\u{FDD1}", "\u{FDD2}"
local OPENING = "^" .. OPEN .. "(%x%x%x%x%x%x)" .. OPENED

local function next_marker(text, from)
  local opening = text:find(OPEN, from, true)
  local closing = text:find(CLOSE, from, true)
  if opening and closing then return math.min(opening, closing) end
  return opening or closing
end

function Str(el)
  local text = el.text
  local at = next_marker(text, 1)
  if not at then return nil end
  local result, from = pandoc.Inlines{}, 1
  while at do
    if at > from then result:insert(pandoc.Str(text:sub(from, at - 1))) end
    local rest = text:sub(at)
    local colour = rest:match(OPENING)
    if colour then
      result:insert(pandoc.RawInline("html", '<span style="color: #' .. colour .. '">'))
      from = at + #OPEN + #colour + #OPENED
    elseif rest:sub(1, #CLOSE) == CLOSE then
      result:insert(pandoc.RawInline("html", "</span>"))
      from = at + #CLOSE
    else
      from = at + #OPEN
    end
    at = next_marker(text, from)
  end
  if from <= #text then result:insert(pandoc.Str(text:sub(from))) end
  return result
end
