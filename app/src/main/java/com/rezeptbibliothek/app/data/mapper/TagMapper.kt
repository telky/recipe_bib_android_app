package com.rezeptbibliothek.app.data.mapper

import com.rezeptbibliothek.app.data.local.entity.TagEntity

/**
 * Extension functions for mapping between TagEntity and domain tag names.
 */

/**
 * Extracts the tag name from a [TagEntity].
 */
fun TagEntity.toName(): String = name
