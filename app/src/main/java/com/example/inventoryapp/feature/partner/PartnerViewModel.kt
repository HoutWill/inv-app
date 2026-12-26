package com.example.inventoryapp.feature.partner

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.inventoryapp.data.local.AppDatabase
import com.example.inventoryapp.data.local.dao.UserDao
import com.example.inventoryapp.data.local.entity.PartnerConnectionWithUser
import com.example.inventoryapp.data.local.entity.SupplierEntity
import com.example.inventoryapp.data.local.entity.UserEntity
import com.example.inventoryapp.data.repository.PartnerConnectionRepository
import com.example.inventoryapp.data.repository.SupplierRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Immutable UI state snapshot for partner network search, connection actions,
 * and supplier directory management.
 */
data class PartnerUiState(
    val searchResult: UserEntity? = null,
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val isSubmitting: Boolean = false,
    val actionMessage: String? = null,
    val suppliers: List<SupplierEntity> = emptyList()
)

/**
 * Feature ViewModel owning Middleman <-> Supplier partner connections and the supplier directory.
 *
 * Uses constructor-injected repositories and [UserDao] so it is directly unit-testable on the JVM.
 * Use [PartnerViewModelFactory] when instantiating from Compose or Android UI layers.
 *
 * Responsibilities:
 * - Cross-role partner lookup by unique partner ID or phone number
 * - Sending, accepting, declining, cancelling, and disconnecting partner requests
 * - Reactive streams for incoming requests, sent requests, active connections, and pending counts
 * - Supplier directory CRUD (`saveSupplier`, `toggleSupplierActive`, `deleteSupplier`, `clearAllSuppliers`)
 * - Resolving partner user profiles via [UserDao]
 */
class PartnerViewModel(
    private val partnerConnectionRepository: PartnerConnectionRepository,
    private val supplierRepository: SupplierRepository,
    private val userDao: UserDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(PartnerUiState())
    val uiState: StateFlow<PartnerUiState> = _uiState.asStateFlow()

    val suppliers: StateFlow<List<SupplierEntity>> = supplierRepository.allSuppliers
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeSuppliers: StateFlow<List<SupplierEntity>> = supplierRepository.activeSuppliers
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            supplierRepository.allSuppliers.collect { list ->
                _uiState.update { it.copy(suppliers = list) }
            }
        }
    }

    /**
     * Searches for a partner matching [query] (unique code or phone number) with strict
     * cross-role validation relative to [currentUser].
     */
    fun searchPartner(query: String, currentUser: UserEntity) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isSearching = true, searchError = null, actionMessage = null)
            }
            val result = partnerConnectionRepository.searchPartner(query, currentUser)
            result.fold(
                onSuccess = { candidate ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            searchResult = candidate,
                            searchError = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            searchResult = null,
                            searchError = error.message ?: "Partner not found"
                        )
                    }
                }
            )
        }
    }

    fun clearPartnerSearch() {
        _uiState.update {
            it.copy(
                searchResult = null,
                isSearching = false,
                searchError = null,
                actionMessage = null
            )
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(searchError = null, actionMessage = null) }
    }

    /**
     * Sends a connection request from [sender] to [target] with an optional [note].
     */
    fun sendConnectionRequest(
        sender: UserEntity,
        target: UserEntity,
        note: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, searchError = null) }
            val result = partnerConnectionRepository.sendConnectionRequest(sender, target, note)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionMessage = "Connection request sent to ${target.fullName}!",
                            searchResult = null
                        )
                    }
                    onComplete(true)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            searchError = error.message ?: "Failed to send request"
                        )
                    }
                    onComplete(false)
                }
            )
        }
    }

    fun acceptConnection(connectionId: String, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, searchError = null) }
            val result = partnerConnectionRepository.acceptConnection(connectionId)
            _uiState.update {
                it.copy(
                    isSubmitting = false,
                    actionMessage = if (result.isSuccess) "Partner connected." else null,
                    searchError = result.exceptionOrNull()?.message
                )
            }
            onComplete(result)
        }
    }

    fun declineConnection(connectionId: String, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, searchError = null) }
            val result = partnerConnectionRepository.declineConnection(connectionId)
            _uiState.update {
                it.copy(
                    isSubmitting = false,
                    actionMessage = if (result.isSuccess) "Connection request declined." else null,
                    searchError = result.exceptionOrNull()?.message
                )
            }
            onComplete(result)
        }
    }

    fun cancelConnectionRequest(connectionId: String, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, searchError = null) }
            val result = partnerConnectionRepository.cancelRequest(connectionId)
            _uiState.update {
                it.copy(
                    isSubmitting = false,
                    actionMessage = if (result.isSuccess) "Connection request cancelled." else null,
                    searchError = result.exceptionOrNull()?.message
                )
            }
            onComplete(result)
        }
    }

    fun disconnectPartner(connectionId: String, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, searchError = null) }
            val result = partnerConnectionRepository.disconnectPartner(connectionId)
            _uiState.update {
                it.copy(
                    isSubmitting = false,
                    actionMessage = if (result.isSuccess) "Partner disconnected." else null,
                    searchError = result.exceptionOrNull()?.message
                )
            }
            onComplete(result)
        }
    }

    fun observeIncomingRequests(userId: String): Flow<List<PartnerConnectionWithUser>> {
        return partnerConnectionRepository.observeIncomingRequests(userId)
    }

    fun observeSentRequests(userId: String): Flow<List<PartnerConnectionWithUser>> {
        return partnerConnectionRepository.observeSentRequests(userId)
    }

    fun observeActiveConnections(userId: String): Flow<List<PartnerConnectionWithUser>> {
        return partnerConnectionRepository.observeActiveConnections(userId)
    }

    fun observePendingIncomingCount(userId: String): Flow<Int> {
        return partnerConnectionRepository.observePendingIncomingCount(userId)
    }

    suspend fun findUserById(userId: String): UserEntity? = withContext(Dispatchers.IO) {
        userDao.findById(userId)
    }

    fun saveSupplier(supplier: SupplierEntity, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = supplierRepository.saveSupplier(supplier)
            onComplete(result)
        }
    }

    fun toggleSupplierActive(id: String, isActive: Boolean, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = supplierRepository.toggleActive(id, isActive)
            onComplete(result)
        }
    }

    fun deleteSupplier(supplier: SupplierEntity, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = supplierRepository.deleteSupplier(supplier)
            onComplete(result)
        }
    }

    fun clearAllSuppliers(onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = supplierRepository.clearAllSuppliers()
            onComplete(result)
        }
    }
}

/**
 * Factory creating [PartnerViewModel] backed by the singleton Room [AppDatabase].
 */
class PartnerViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PartnerViewModel::class.java)) {
            val db = AppDatabase.getDatabase(application)
            val partnerRepo = PartnerConnectionRepository(
                partnerConnectionDao = db.partnerConnectionDao(),
                userDao = db.userDao(),
                supplierDao = db.supplierDao()
            )
            val supplierRepo = SupplierRepository(db.supplierDao())
            return PartnerViewModel(
                partnerConnectionRepository = partnerRepo,
                supplierRepository = supplierRepo,
                userDao = db.userDao()
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
