package dev.iris.ssh.app

import android.content.Context
import dev.iris.ssh.core.crypto.DatabaseKeyProvider
import dev.iris.ssh.core.crypto.KeystoreSecretStore
import dev.iris.ssh.core.crypto.SecretStore
import dev.iris.ssh.core.data.HostRepository
import dev.iris.ssh.core.data.HostRepositoryImpl
import dev.iris.ssh.core.data.IdentityRepository
import dev.iris.ssh.core.data.IdentityRepositoryImpl
import dev.iris.ssh.core.data.KnownHostRepository
import dev.iris.ssh.core.data.KnownHostRepositoryImpl
import dev.iris.ssh.core.database.DatabaseFactory
import dev.iris.ssh.core.database.IrisDatabase
import dev.iris.ssh.core.model.HostProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import dev.iris.ssh.service.session.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * 手动依赖容器（进程内单例）。
 * 数据库使用 SQLCipher；密钥由 Keystore 包裹，只在首次访问时于 IO 线程初始化。
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val database: IrisDatabase by lazy {
        DatabaseFactory.create(appContext, DatabaseKeyProvider(appContext).getOrCreate())
    }

    val hostRepository: HostRepository by lazy { HostRepositoryImpl(database.hostDao()) }
    val identityRepository: IdentityRepository by lazy { IdentityRepositoryImpl(database.identityDao()) }
    val knownHostRepository: KnownHostRepository by lazy { KnownHostRepositoryImpl(database.knownHostDao()) }
    val secretStore: SecretStore by lazy { KeystoreSecretStore(appContext) }
    val settings: SettingsStore by lazy { SettingsStore(appContext) }
    val sessionManager: SessionManager by lazy {
        SessionManager(
            context = appContext,
            scope = scope,
            hostRepository = hostRepository,
            identityRepository = identityRepository,
            knownHostRepository = knownHostRepository,
            secretStore = secretStore,
        )
    }

    private val _home = MutableStateFlow<HomeData>(HomeData.Loading)
    val home = _home.asStateFlow()

    init { observeHosts() }

    fun retryLoading() {
        if (_home.compareAndSet(HomeData.Failed, HomeData.Loading)) observeHosts()
    }

    // 进程启动就发起首次查询，Room 在查询时才真正打开加密数据库。
    private fun observeHosts() {
        scope.launch {
            try {
                hostRepository.observeAll().collect { _home.value = HomeData.Ready(it) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _home.value = HomeData.Failed
            }
        }
    }
}

sealed interface HomeData {
    data object Loading : HomeData
    data object Failed : HomeData
    data class Ready(val hosts: List<HostProfile>) : HomeData
}
