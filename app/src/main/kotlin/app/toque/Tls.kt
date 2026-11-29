package app.toque

import android.content.Context
import java.security.KeyStore
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

/**
 * Android 6 ne connaît pas les autorités récentes (Let's Encrypt, Google…) : leurs certificats racine publics, pris dans
 * le Java officiel, sont ajoutés à ceux du système (res/raw/racines.pem). Rien n'est désactivé : un certificat refusé
 * par les deux listes reste refusé, et le nom du site est toujours vérifié.
 */
object Tls {
    fun install(c: Context) {
        val certs = c.resources.openRawResource(R.raw.racines).use { CertificateFactory.getInstance("X.509").generateCertificates(it) }
        val ks = KeyStore.getInstance(KeyStore.getDefaultType())
        ks.load(null, null)
        for ((i, x) in certs.withIndex()) ks.setCertificateEntry("racine-$i", x)
        val system = manager(null)
        val extra = manager(ks)
        val both = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<X509Certificate>, authType: String) = system.checkClientTrusted(chain, authType)

            override fun checkServerTrusted(chain: Array<X509Certificate>, authType: String) {
                try {
                    system.checkServerTrusted(chain, authType)
                } catch (_: CertificateException) {
                    extra.checkServerTrusted(chain, authType)
                }
            }

            override fun getAcceptedIssuers(): Array<X509Certificate> = system.acceptedIssuers + extra.acceptedIssuers
        }
        val ssl = SSLContext.getInstance("TLS")
        ssl.init(null, arrayOf(both), null)
        HttpsURLConnection.setDefaultSSLSocketFactory(ssl.socketFactory)
    }

    private fun manager(ks: KeyStore?): X509TrustManager {
        val f = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        f.init(ks)
        return f.trustManagers.filterIsInstance<X509TrustManager>().first()
    }
}
