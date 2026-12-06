package com.scrapmetal.pro.domain.usecase.material

import com.scrapmetal.pro.data.local.dao.MaterialWithHistory
import com.scrapmetal.pro.domain.repository.MaterialPriceRepository
import com.scrapmetal.pro.utils.Resource
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetMaterialListUseCase @Inject constructor(
    private val repository: MaterialPriceRepository
) {
    operator fun invoke(): Flow<Resource<List<MaterialWithHistory>>> {
        return repository.getAllMaterialsWithHistory()
    }
}
