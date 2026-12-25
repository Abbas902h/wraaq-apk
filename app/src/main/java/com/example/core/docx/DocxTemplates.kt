package com.example.core.docx

enum class DocumentTemplate(val id: String, val titleAr: String, val subtitleAr: String) {
    BLANK("blank", "مستند فارغ", "ابدأ الكتابة بحرية من الصفر"),
    LETTER("letter", "رسالة رسمية", "ترويسة وتنسيق احترافي جاهز"),
    REPORT("report", "تقرير عمل", "عناوين منظمة وجدول بيانات"),
    ARTICLE("article", "مقال أدبي", "خط أميري كلاسيكي واقتباسات"),
}

object DocxTemplates {

    fun create(template: DocumentTemplate, defaultFont: String = "Cairo"): DocxDocumentModel {
        return when (template) {
            DocumentTemplate.BLANK -> DocxDocumentModel(
                title = "مستند جديد",
                blocks = listOf(
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "",
                                fontFamily = defaultFont,
                                fontSizePt = 14f,
                            )
                        ),
                        style = ParagraphStyle.NORMAL,
                        alignment = ParagraphAlignment.RIGHT,
                        isRtl = true,
                    )
                ),
                lastKnownDefaultFont = defaultFont,
            )

            DocumentTemplate.LETTER -> DocxDocumentModel(
                title = "رسالة رسمية",
                blocks = listOf(
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "بسم الله الرحمن الرحيم",
                                fontFamily = "Amiri",
                                fontSizePt = 16f,
                                isBold = true,
                                textColorHex = "1B4D5C",
                            )
                        ),
                        alignment = ParagraphAlignment.CENTER,
                        spaceAfterPt = 12f,
                    ),
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "التاريخ: ٢٤ ديسمبر ٢٠٢٦\nالموضوع: طلب تعاون واعتماد الخطة الجديدة",
                                fontFamily = defaultFont,
                                fontSizePt = 12f,
                                isBold = true,
                                textColorHex = "536066",
                            )
                        ),
                        alignment = ParagraphAlignment.RIGHT,
                        spaceAfterPt = 10f,
                        hasBottomBorder = true,
                    ),
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "السادة إدارة التطوير المحترمين،",
                                fontFamily = defaultFont,
                                fontSizePt = 14f,
                                isBold = true,
                                textColorHex = "1A2124",
                            )
                        ),
                        spaceBeforePt = 8f,
                        spaceAfterPt = 8f,
                    ),
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "تحية طيبة وبعد،\nنود إفادتكم بجاهزية النسخة المحدثة من مستندات المشروع مع الحفاظ الكامل على التنسيقات المعتمدة والخطوط المخصصة. نرجو التكرم بمراجعة البنود المرفقة وإفادتنا بملاحظاتكم خلال أسبوع عمل.",
                                fontFamily = defaultFont,
                                fontSizePt = 13.5f,
                            )
                        ),
                        alignment = ParagraphAlignment.JUSTIFY,
                        lineSpacingMultiplier = 1.6f,
                        spaceAfterPt = 12f,
                    ),
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "وتفضلوا بقبول فائق الاحترام والتقدير،",
                                fontFamily = defaultFont,
                                fontSizePt = 13.5f,
                            )
                        ),
                        spaceAfterPt = 16f,
                    ),
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "فريق التحرير والتنسيق",
                                fontFamily = "Amiri",
                                fontSizePt = 15f,
                                isBold = true,
                                textColorHex = "1B4D5C",
                            )
                        ),
                        alignment = ParagraphAlignment.LEFT,
                    ),
                ),
                lastKnownDefaultFont = defaultFont,
            )

            DocumentTemplate.REPORT -> DocxDocumentModel(
                title = "تقرير عمل ربع سنوي",
                blocks = listOf(
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "التقرير التنفيذي للربع الرابع",
                                fontFamily = defaultFont,
                                fontSizePt = 24f,
                                isBold = true,
                                textColorHex = "1B4D5C",
                            )
                        ),
                        style = ParagraphStyle.TITLE,
                        spaceAfterPt = 4f,
                    ),
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "ملخص الأداء والإنجازات والأهداف القادمة",
                                fontFamily = defaultFont,
                                fontSizePt = 14f,
                                textColorHex = "536066",
                            )
                        ),
                        style = ParagraphStyle.SUBTITLE,
                        hasBottomBorder = true,
                        spaceAfterPt = 12f,
                    ),
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "أولاً: أبرز المؤشرات",
                                fontFamily = defaultFont,
                                fontSizePt = 17f,
                                isBold = true,
                                textColorHex = "1B4D5C",
                            )
                        ),
                        style = ParagraphStyle.HEADING_2,
                        spaceBeforePt = 6f,
                        spaceAfterPt = 6f,
                    ),
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "اكتمال تطوير نظام الخطوط المخصصة بصيغ TTF و OTF و WOFF و WOFF2.",
                                fontFamily = defaultFont,
                                fontSizePt = 13f,
                            )
                        ),
                        listType = ListType.BULLET,
                        spaceAfterPt = 4f,
                    ),
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "دعم التصدير الاحترافي إلى صيغتي DOCX و PDF بنفس التنسيقات والهوامش.",
                                fontFamily = defaultFont,
                                fontSizePt = 13f,
                            )
                        ),
                        listType = ListType.BULLET,
                        spaceAfterPt = 10f,
                    ),
                    DocBlock.Table(
                        isRtl = true,
                        rows = listOf(
                            TableRow(
                                isHeader = true,
                                cells = listOf(
                                    headerCell("البند", defaultFont),
                                    headerCell("الحالة", defaultFont),
                                    headerCell("نسبة الإنجاز", defaultFont),
                                )
                            ),
                            TableRow(
                                cells = listOf(
                                    bodyCell("تصميم واجهة المحرر", defaultFont),
                                    bodyCell("مكتمل", defaultFont),
                                    bodyCell("100%", defaultFont),
                                )
                            ),
                            TableRow(
                                cells = listOf(
                                    bodyCell("تضمين الخطوط في التصدير", defaultFont),
                                    bodyCell("قيد المراجعة", defaultFont),
                                    bodyCell("95%", defaultFont),
                                )
                            ),
                        ),
                    ),
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "يمكنك النقر على أي فقرة أو خلية داخل الجدول للتعديل المباشر أو تغيير الخط من الشريط السفلي.",
                                fontFamily = defaultFont,
                                fontSizePt = 12f,
                                isItalic = true,
                                textColorHex = "536066",
                            )
                        ),
                        spaceBeforePt = 10f,
                        shadingHex = "F2EFE8",
                        hasStartAccentBorder = true,
                    ),
                ),
                lastKnownDefaultFont = defaultFont,
            )

            DocumentTemplate.ARTICLE -> DocxDocumentModel(
                title = "جماليات الخط العربي في الطباعة الرقمية",
                blocks = listOf(
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "جماليات الخط العربي في الطباعة الرقمية",
                                fontFamily = "Amiri",
                                fontSizePt = 26f,
                                isBold = true,
                                textColorHex = "1B4D5C",
                            )
                        ),
                        style = ParagraphStyle.TITLE,
                        alignment = ParagraphAlignment.RIGHT,
                        spaceAfterPt = 8f,
                    ),
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "«إنّ الخطَّ الجميلَ يزيدُ الحقَّ وضوحاً، ويمنحُ المعنى هيبتَهُ على الورق والشاشة.»",
                                fontFamily = "Amiri",
                                fontSizePt = 16f,
                                isItalic = true,
                                textColorHex = "7A2E2E",
                            )
                        ),
                        style = ParagraphStyle.QUOTE,
                        shadingHex = "F8F4EC",
                        hasStartAccentBorder = true,
                        spaceAfterPt = 12f,
                        lineSpacingMultiplier = 1.6f,
                    ),
                    DocBlock.Paragraph(
                        runs = listOf(
                            TextRun(
                                text = "مع تطور صيغ الخطوط الحديثة مثل ",
                                fontFamily = "Amiri",
                                fontSizePt = 15f,
                            ),
                            TextRun(
                                text = "WOFF2",
                                fontFamily = "Cairo",
                                fontSizePt = 13.5f,
                                isBold = true,
                                textColorHex = "7A3E5B",
                            ),
                            TextRun(
                                text = " و ",
                                fontFamily = "Amiri",
                                fontSizePt = 15f,
                            ),
                            TextRun(
                                text = "OpenType",
                                fontFamily = "Cairo",
                                fontSizePt = 13.5f,
                                isBold = true,
                                textColorHex = "1B4D5C",
                            ),
                            TextRun(
                                text = " أصبح بإمكان الكاتب العربي اختيار المحرف الذي يليق بنصّه دون التقيّد بخطوط النظام التقليدية. يمنحك هذا المحرر حرية استيراد أي خط وتضمينه في ملفات DOCX و PDF بدقة كاملة.",
                                fontFamily = "Amiri",
                                fontSizePt = 15f,
                            ),
                        ),
                        alignment = ParagraphAlignment.JUSTIFY,
                        lineSpacingMultiplier = 1.7f,
                        spaceAfterPt = 12f,
                    ),
                ),
                lastKnownDefaultFont = "Amiri",
            )
        }
    }

    private fun headerCell(text: String, font: String) = TableCell(
        shadingHex = "1B4D5C",
        paragraphs = listOf(
            DocBlock.Paragraph(
                runs = listOf(
                    TextRun(
                        text = text,
                        fontFamily = font,
                        fontSizePt = 12f,
                        isBold = true,
                        textColorHex = "FFFFFF",
                    )
                ),
                alignment = ParagraphAlignment.CENTER,
                spaceAfterPt = 2f,
            )
        )
    )

    private fun bodyCell(text: String, font: String) = TableCell(
        paragraphs = listOf(
            DocBlock.Paragraph(
                runs = listOf(
                    TextRun(
                        text = text,
                        fontFamily = font,
                        fontSizePt = 12f,
                        textColorHex = "1A2124",
                    )
                ),
                alignment = ParagraphAlignment.CENTER,
                spaceAfterPt = 2f,
            )
        )
    )
}
