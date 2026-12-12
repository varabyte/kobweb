---
title: "FOOTNOTES"
---

This document exercises the Markdown footnotes feature[^1] thoroughly.

[^1]: This is a footnote, which shows at the end of the page.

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

Footnotes also work within `{{{ }}}` blocks:

{{{ Folders

* This reference is inside the block, but its definition is outside[^outside]
* This reference and its definition are both inside the block[^inside]

[^inside]: This definition is written inside the `Folders` block and also referenced inside of it.
[^from-block]: This definition is also written inside the block, but it is only referenced outside of it.

}}}

A footnote that is never referenced is left out of the page, so the definition below this paragraph is not rendered.

[^unused]: Nobody references this footnote, so you should not see this text anywhere.

A reference without a definition stays as plain text: [^undefined]. So does an escaped reference: \[^named].

[^outside]: This definition is written outside the `Folders` block.

And this reference is outside the `Folders` block, but its definition is inside[^from-block].

Thus concludes our footnotes demo[^the-end].

[^the-end]: This definition is written at the end of the Markdown document, but another footnote will appear after it,
as references inside footnote definitions will be processed after the main document itself.
