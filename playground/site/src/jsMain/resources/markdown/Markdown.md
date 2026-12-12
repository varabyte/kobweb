---
title: "MARKDOWN"
---

This site is generated from Markdown.

Create rich, dynamic web apps with ease, leveraging [Kotlin](https://kotlinlang.org/) and [Compose HTML](https://github.com/JetBrains/compose-multiplatform#compose-html).

Markdown of course supports **bold**, _italic_, and _**bold italic**_ text.

It also supports

```
Multi-line
code blocks
```

and tables:

| Tables | Are    | Cool   |
|--------|--------|--------|
| cell 1 | cell 2 | cell 3 |

and `inline` code as well.

* And
* list
* items

and images:

![Kobweb logo](/logo.png "Unused title")

and footnotes[^1].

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

---

You can use blockquotes:

> [!QUOTE]
> The trouble with quotes on the internet is you never know if they are genuine.
>
> -- Abraham Lincoln

You can link to other Markdown documents with their route overrides resolved correctly (except for dynamic overrides):

[documents/INDEX.md](documents/INDEX.md)<br>
[KotlinLanguage.md](jetbrains/KotlinLanguage.md) (`routeOverride: languages/kotlin`)<br>
[documents/Bananas.md](documents/Bananas.md) (`routeOverride: /fruits/`)<br>
[files/external.md](/files/external.md) (Linking to a Markdown file outside of the processed markdown files)<br>

You can use <span id="md-inline-demo">inlined html</span> tags. You can inspect this page to see that "inlined html" is
wrapped in a span.

This is [an example][id] reference-style link.

Here is an example of [a link using `code` formatting](https://example.com).

You can also use block tags, like `<a>` and `<pre>`. Here, we use html blocks to create a Discord badge:

<a href="https://discord.gg/5NZ2GKV5Cs">
<img alt="Varabyte Discord" src="https://img.shields.io/discord/886036660767305799.svg?label=&logo=discord&logoColor=ffffff&color=7389D8&labelColor=6A7EC2" />
</a>

```
<a href="https://discord.gg/5NZ2GKV5Cs">
<img alt="Varabyte Discord" src="https://img.shields.io/discord/886036660767305799.svg?label=&logo=discord&logoColor=ffffff&color=7389D8&labelColor=6A7EC2" />
</a>
```

Alternately, you can use `{{{ code }}}` to call into Kotlin code, which itself can make Compose HTML calls.

For example, here is a widget that turns bullet points into folder icons:

{{{ Folders

* src
  * main
    * kotlin
      * main.kt
    * resources
      * public
        * favicon.ico

}}}

And though it may not appear it, the following link is actually provided by Kotlin code:

{{{ GoHomeLink }}}

[id]: http://example.com/
