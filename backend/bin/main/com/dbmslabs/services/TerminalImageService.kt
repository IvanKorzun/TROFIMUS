package com.dbmslabs.services

import java.awt.*
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class TerminalImageService {
    fun generateTerminalImage(text: String, outputFile: File, title: String = "bash") {
        val lines = text.lines()
        
        // Настройки для высокого разрешения (Scale x2)
        val scale = 2
        val padding = 20 * scale
        val headerHeight = 32 * scale
        val fontSize = 14 * scale
        val cornerRadius = 10 * scale
        
        val font = Font(Font.MONOSPACED, Font.PLAIN, fontSize)
        
        // Вычисляем базовые размеры (с учетом scale)
        val tempImg = BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
        val gTemp = tempImg.createGraphics()
        gTemp.font = font
        val metrics = gTemp.fontMetrics
        
        val textWidth = lines.maxOfOrNull { metrics.stringWidth(it) } ?: (400 * scale)
        val width = textWidth + padding * 2
        val height = (lines.size * metrics.height) + padding * 2 + headerHeight
        gTemp.dispose()

        // Создаем изображение с прозрачным фоном (ARGB) для скругленных углов
        val image = BufferedImage(width.coerceAtLeast(600 * scale), height, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        
        // Включаем сглаживание для отрисовки кривых и текста
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)

        val fullWidth = image.width
        val fullHeight = image.height

        // 1. Рисуем фон основного окна терминала со скругленными углами
        g.color = Color(30, 30, 30) // Mac Terminal Dark Gray
        g.fillRoundRect(0, 0, fullWidth, fullHeight, cornerRadius, cornerRadius)

        // 2. Рисуем шапку окна (Header)
        g.color = Color(55, 55, 55) // Светло-серый цвет панели macOS
        g.fillRoundRect(0, 0, fullWidth, headerHeight + cornerRadius, cornerRadius, cornerRadius)
        // Закрашиваем нижние скругления шапки, чтобы она была плоской снизу
        g.fillRect(0, headerHeight - cornerRadius, fullWidth, cornerRadius)
        
        // Тонкая линия-отбивка под шапкой
        g.color = Color(0, 0, 0, 100) // Полупрозрачный черный
        g.drawLine(0, headerHeight, fullWidth, headerHeight)

        // 3. Рисуем "Светофор" macOS (Кнопки закрыть, свернуть, развернуть)
        val btnDiameter = 12 * scale
        val btnY = (headerHeight - btnDiameter) / 2
        var btnX = 16 * scale

        // Красная (Close)
        g.color = Color(255, 95, 86)
        g.fillOval(btnX, btnY, btnDiameter, btnDiameter)
        btnX += 8 * scale + btnDiameter

        // Желтая (Minimize)
        g.color = Color(255, 189, 46)
        g.fillOval(btnX, btnY, btnDiameter, btnDiameter)
        btnX += 8 * scale + btnDiameter

        // Зеленая (Maximize)
        g.color = Color(39, 201, 63)
        g.fillOval(btnX, btnY, btnDiameter, btnDiameter)

        // 4. Текст заголовка по центру шапки
        val displayTitle = "Terminal"
        g.color = Color(180, 180, 180)
        g.font = Font(Font.SANS_SERIF, Font.BOLD, 13 * scale)
        val titleMetrics = g.fontMetrics
        val titleWidth = titleMetrics.stringWidth(displayTitle)
        val titleY = btnY + (btnDiameter + titleMetrics.ascent) / 2 - (2 * scale)
        g.drawString(displayTitle, (fullWidth - titleWidth) / 2, titleY)

        // 5. Отрисовка текста терминала
        g.font = font
        var textY = headerHeight + padding + metrics.ascent
        
        for (line in lines) {
            val trimmed = line.trimStart()
            when {
                trimmed.startsWith("$") || trimmed.startsWith(">") -> {
                    g.color = Color(248, 250, 252) // Slate-50 для команд
                }
                trimmed.startsWith("--") || trimmed.startsWith("#") || trimmed.startsWith("---") -> {
                    g.color = Color(100, 116, 139) // Slate-500 для комментов
                }
                else -> {
                    g.color = Color(74, 222, 128) // Green-400 для вывода
                }
            }
            g.drawString(line, padding, textY)
            textY += metrics.height
        }

        g.dispose()
        ImageIO.write(image, "png", outputFile)
    }
}