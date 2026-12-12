---
title: "FOOTNOTES"
---

This document exercises the Markdown footnotes feature[^1] thoroughly.

[^1]: This is a footnote; this should show at the end of the page.

---

Footnotes are numbered in the order they are first referenced, so labels can be words[^named] and definitions can live
anywhere on the page[^early].

[^early]: This definition comes first in the source, but it is listed after the `named` footnote.
[^named]: Labels can be any word. **Bold**, _italic_, and [links](https://kobweb.varabyte.com) work in here too.

Referencing a footnote again[^named] reuses its number and adds another back link. Labels ignore case as well[^NAMED].

A footnote can hold several blocks[^blocks], and it can even reference another footnote[^nested].

[^blocks]: This is the first paragraph of the footnote.

    This second paragraph is indented by four spaces, which keeps it in the same footnote.

    * So is
    * this list

[^nested]: This footnote points at another one[^inner].
[^inner]: This footnote is only referenced from inside another footnote.

Footnotes also work across `{{{ code }}}` blocks:

{{{ Folders

* This reference is inside the block, but its definition is outside[^outside]
* This reference and its definition are both inside the block[^inside]

[^inside]: This definition was written inside the `Folders` block.
[^from-block]: This definition was also written inside the block, but it is referenced from outside of it. 
This is currently not supported, so the reference will be rendered as-is instead of being replaced with a number.

}}}

A footnote that is never referenced is left out of the page, so the definition below this paragraph is not rendered.

[^unused]: Nobody references this footnote, so you should not see this text anywhere.

A reference without a definition stays as plain text: [^undefined]. So does an escaped reference: \[^named].

[^outside]: This definition was written outside the `Folders` block.

And this reference is outside the block, but its definition is inside[^from-block].

Footnotes can also carry description and links[^link].

[^link]: This is the description, https://kobweb.varabyte.com