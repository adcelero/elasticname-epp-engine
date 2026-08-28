package pl.elasticname.core.model

import org.junit.Assert._
import org.junit.Test

class RegistryConfigTest {

  @Test
  def testRegistryKeyResolution(): Unit = {
    // Prod mode maps to exact tld (e.g. 'pl')
    assertEquals("pl", RegistryConfig.registryKey("pl", "prod"))
    assertEquals("pl", RegistryConfig.registryKey("pl", "production"))

    // OTE / test mode maps to '${tld}_test' (e.g. 'pl_test')
    assertEquals("pl_test", RegistryConfig.registryKey("pl", "ote"))
    assertEquals("pl_test", RegistryConfig.registryKey("pl", "test"))

    // Mock mode maps to '${tld}_test'
    assertEquals("pl_test", RegistryConfig.registryKey("pl", "mock"))
  }

  @Test
  def testDefaultMockParams(): Unit = {
    val params = RegistryConfig.defaultMockParams("pl")
    assertNotNull(params)
    assertEquals("software_test", params.clientId)
    assertEquals("https://ote-epp.dns.pl/registry/epp", params.url)
    assertEquals("ADC", params.contactPrefix)
    assertEquals(2, params.defaultDns.size)
  }
}
