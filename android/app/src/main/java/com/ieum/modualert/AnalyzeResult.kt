package com.ieum.modualert

import org.json.JSONObject

/** Mirrors backend/schemas/models.py -- the /api/analyze response shape. */
data class SourceRef(val page: Int?, val text: String)

data class ExtractedField(val text: String, val source: SourceRef?)

data class ValidationWarning(val field: String, val message: String)

data class ValidationResult(val status: String, val warnings: List<ValidationWarning>)

data class AnalyzeResult(
    val documentType: String,
    val summary: String,
    val target: ExtractedField?,
    val deadline: ExtractedField?,
    val location: ExtractedField?,
    val money: ExtractedField?,
    val requiredDocuments: List<String>,
    val contact: ExtractedField?,
    val actions: List<String>,
    val validation: ValidationResult,
) {
    companion object {
        private fun parseField(json: JSONObject, key: String): ExtractedField? {
            val obj = json.optJSONObject(key) ?: return null
            val sourceObj = obj.optJSONObject("source")
            val source = sourceObj?.let {
                SourceRef(
                    page = if (it.isNull("page")) null else it.optInt("page"),
                    text = it.optString("text"),
                )
            }
            return ExtractedField(text = obj.optString("text"), source = source)
        }

        private fun parseStringList(json: JSONObject, key: String): List<String> {
            val array = json.optJSONArray(key) ?: return emptyList()
            return (0 until array.length()).map { array.getString(it) }
        }

        fun fromJson(json: JSONObject): AnalyzeResult {
            val validationObj = json.optJSONObject("validation")
            val warnings = validationObj?.optJSONArray("warnings")
            val warningList = warnings?.let {
                (0 until it.length()).map { i ->
                    val w = it.getJSONObject(i)
                    ValidationWarning(w.optString("field"), w.optString("message"))
                }
            } ?: emptyList()

            return AnalyzeResult(
                documentType = json.optString("document_type"),
                summary = json.optString("summary"),
                target = parseField(json, "target"),
                deadline = parseField(json, "deadline"),
                location = parseField(json, "location"),
                money = parseField(json, "money"),
                requiredDocuments = parseStringList(json, "required_documents"),
                contact = parseField(json, "contact"),
                actions = parseStringList(json, "actions"),
                validation = ValidationResult(
                    status = validationObj?.optString("status") ?: "passed",
                    warnings = warningList,
                ),
            )
        }
    }
}
