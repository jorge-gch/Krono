package com.krono.app.data.mapper

import com.krono.app.data.local.entity.CategoryEntity
import com.krono.app.data.local.entity.CategoryWithTaskCountRow
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.CategoryWithTaskCount

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    colorHex = colorHex,
    iconName = iconName,
    isDefault = isDefault,
    systemKey = systemKey,
    sortOrder = sortOrder,
    createdAtMillis = createdAt,
)

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    name = name,
    colorHex = colorHex,
    iconName = iconName,
    isDefault = isDefault,
    systemKey = systemKey,
    sortOrder = sortOrder,
    createdAt = createdAtMillis,
)

fun CategoryWithTaskCountRow.toDomain(): CategoryWithTaskCount = CategoryWithTaskCount(
    category = category.toDomain(),
    totalTaskCount = totalTaskCount,
    pendingTaskCount = pendingTaskCount,
    completedTaskCount = completedTaskCount,
)
