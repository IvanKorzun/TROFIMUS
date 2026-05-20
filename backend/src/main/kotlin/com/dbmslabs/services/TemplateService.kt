package com.dbmslabs.services

import freemarker.template.Configuration
import java.io.StringWriter

class TemplateService(private val freemarkerConfig: Configuration) {

    fun renderTemplate(templateName: String, parameters: Map<String, Any>): String {
        val template = freemarkerConfig.getTemplate(templateName)
        val writer = StringWriter()
        template.process(parameters, writer)
        return writer.toString()
    }

    fun renderInlineTemplate(content: String, parameters: Map<String, Any>): String {
        val template = freemarker.template.Template("inline", java.io.StringReader(content), freemarkerConfig)
        val writer = StringWriter()
        template.process(parameters, writer)
        return writer.toString()
    }
}
