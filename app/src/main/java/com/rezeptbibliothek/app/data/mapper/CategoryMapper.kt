package com.rezeptbibliothek.app.data.mapper

import com.rezeptbibliothek.app.data.local.entity.CategoryEntity

/**
 * Extension functions for mapping between CategoryEntity and domain category names.
 */

/**
 * Extracts the category name from a [CategoryEntity].
 */
fun CategoryEntity.toName(): String = name
