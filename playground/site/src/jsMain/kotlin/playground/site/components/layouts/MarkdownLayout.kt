package playground.site.components.layouts

import androidx.compose.runtime.*
import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.compose.foundation.layout.Column
import com.varabyte.kobweb.compose.ui.Modifier
import com.varabyte.kobweb.compose.ui.modifiers.*
import com.varabyte.kobweb.core.data.add
import com.varabyte.kobweb.core.init.InitRoute
import com.varabyte.kobweb.core.init.InitRouteContext
import com.varabyte.kobweb.core.layout.Layout
import com.varabyte.kobwebx.markdown.markdown
import org.jetbrains.compose.web.css.*
import playground.sitelib.components.layouts.PageLayoutData

@InitRoute
fun initMarkdownLayout(ctx: InitRouteContext) {
    val fm = ctx.markdown!!.frontMatter
    ctx.data.add(PageLayoutData(fm["title"]?.singleOrNull() ?: "(Markdown missing title)"))
}

@Composable
@Layout("playground.sitelib.components.layouts.PageLayout")
fun MarkdownLayout(content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().textAlign(TextAlign.Left).padding(leftRight = 2.5.vw)) {
        content()
    }
}
