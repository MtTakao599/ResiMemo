package com.mttakao.resimemo.domain.recurring

import com.mttakao.resimemo.data.db.entity.RecurringOccurrenceEntity
import com.mttakao.resimemo.data.db.entity.RecurringTemplateEntity

object RecurringEntryListBuilder {

    data class MonthEntry(
        val template: RecurringTemplateEntity,
        val occurrence: RecurringOccurrenceEntity?
    )

    data class MonthPartition(
        val candidates: List<MonthEntry>,
        val registered: List<MonthEntry>
    )

    fun partitionForMonth(
        templates: List<RecurringTemplateEntity>,
        occurrences: List<RecurringOccurrenceEntity>,
        yearMonth: String
    ): MonthPartition {
        val occurrenceByTemplateId = occurrences.associateBy { it.templateId }
        val activeTemplates = templates.filter { it.isActive }
        val candidates = mutableListOf<MonthEntry>()
        val registered = mutableListOf<MonthEntry>()

        for (template in activeTemplates.sortedWith(compareBy({ it.title }, { it.id }))) {
            val occurrence = occurrenceByTemplateId[template.id]
            val entry = MonthEntry(template = template, occurrence = occurrence)
            if (occurrence == null) {
                candidates += entry
            } else {
                registered += entry
            }
        }

        return MonthPartition(candidates = candidates, registered = registered)
    }
}
