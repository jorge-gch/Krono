package com.krono.app.domain.usecase.task

import com.krono.app.domain.model.Task
import javax.inject.Inject

data class TaskValidationResult(
    val isValid: Boolean,
    val titleError: String? = null,
    val descriptionError: String? = null,
)

class ValidateTaskUseCase @Inject constructor() {

    operator fun invoke(title: String, description: String): TaskValidationResult {
        val trimmedTitle = title.trim()
        val trimmedDescription = description.trim()

        val titleError = when {
            trimmedTitle.isEmpty() -> "El título es obligatorio."
            trimmedTitle.length > Task.MAX_TITLE_LENGTH ->
                "El título no puede superar ${Task.MAX_TITLE_LENGTH} caracteres."
            else -> null
        }

        val descriptionError = if (trimmedDescription.length > Task.MAX_DESCRIPTION_LENGTH) {
            "La descripción no puede superar ${Task.MAX_DESCRIPTION_LENGTH} caracteres."
        } else {
            null
        }

        return TaskValidationResult(
            isValid = titleError == null && descriptionError == null,
            titleError = titleError,
            descriptionError = descriptionError,
        )
    }
}
