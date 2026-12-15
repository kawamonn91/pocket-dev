package com.ttech.pocketdev

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectionTargetTest {

    @Test
    fun `ホストだけならhttpと既定ポートを補う`() {
        assertEquals("http://192.168.1.10:8765", ConnectionTarget.normalizeBaseUrl("192.168.1.10"))
    }

    @Test
    fun `ポート指定はそのまま使う`() {
        assertEquals("http://192.168.1.10:9000", ConnectionTarget.normalizeBaseUrl("192.168.1.10:9000"))
    }

    @Test
    fun `末尾のスラッシュと前後の空白を落とす`() {
        assertEquals("http://pc.local:8765", ConnectionTarget.normalizeBaseUrl("  http://pc.local:8765/  "))
    }

    @Test
    fun `httpsは443を既定にする`() {
        assertEquals("https://example.com:443", ConnectionTarget.normalizeBaseUrl("https://example.com"))
    }

    @Test
    fun `パスが付いていても取り除く`() {
        assertEquals("http://pc.local:8765", ConnectionTarget.normalizeBaseUrl("http://pc.local:8765/ide.html"))
    }

    @Test
    fun `空や不正な入力はnull`() {
        assertNull(ConnectionTarget.normalizeBaseUrl(""))
        assertNull(ConnectionTarget.normalizeBaseUrl("   "))
        assertNull(ConnectionTarget.normalizeBaseUrl("http://"))
        assertNull(ConnectionTarget.normalizeBaseUrl("ftp://192.168.1.10"))
        assertNull(ConnectionTarget.normalizeBaseUrl("192.168.1.10:99999"))
    }

    @Test
    fun `スキームだけの入力はnull`() {
        assertNull(ConnectionTarget.normalizeBaseUrl("http://"))
        assertNull(ConnectionTarget.normalizeBaseUrl("https://"))
        assertNull(ConnectionTarget.normalizeBaseUrl("http:///"))
    }

    @Test
    fun `ホスト名は小文字に揃える`() {
        assertEquals("http://pc.local:8765", ConnectionTarget.normalizeBaseUrl("http://PC.Local:8765"))
    }

    @Test
    fun `画面のURLにトークンを載せる`() {
        val target = ConnectionTarget("http://192.168.1.10:8765", "abc-123_XY")

        assertEquals("http://192.168.1.10:8765/?token=abc-123_XY", target.terminalUrl)
        assertEquals("http://192.168.1.10:8765/ide.html?token=abc-123_XY", target.ideUrl)
    }

    @Test
    fun `トークンに記号が含まれてもURLエンコードする`() {
        val target = ConnectionTarget("http://pc.local:8765", "a+b/c=d")
        assertTrue(target.terminalUrl.endsWith("/?token=a%2Bb%2Fc%3Dd"))
    }

    @Test
    fun `自分のホストかどうかを判定する`() {
        val target = ConnectionTarget("http://192.168.1.10:8765", "t")

        assertTrue(target.isOwnHost("http://192.168.1.10:8765/ide.html"))
        assertTrue(target.isOwnHost("http://192.168.1.10:8765/api/fs/list?path="))
        assertFalse(target.isOwnHost("http://192.168.1.11:8765/"))
        assertFalse(target.isOwnHost("http://192.168.1.10:9000/"))
        assertFalse(target.isOwnHost("https://192.168.1.10:8765/"))
        assertFalse(target.isOwnHost("https://example.com/"))
        assertFalse(target.isOwnHost("not a url"))
    }

    @Test
    fun `既定ポートが省略されたURLも自分のホストとみなす`() {
        val target = ConnectionTarget("https://example.com:443", "t")
        assertTrue(target.isOwnHost("https://example.com/ide.html"))
    }

    @Test
    fun `pocketLinuxヘルパーでローカルURLと既定値が生成される`() {
        val target = ConnectionTarget.pocketLinux("secret-token")
        assertEquals("http://127.0.0.1:8765", target.baseUrl)
        assertEquals("secret-token", target.token)
        assertEquals(TargetType.POCKET_LINUX, target.type)
        assertEquals("Pocket Linux", target.displayName)
    }

    @Test
    fun `pocketLinuxヘルパーでポート指定が反映される`() {
        val target = ConnectionTarget.pocketLinux("secret-token", port = 9000)
        assertEquals("http://127.0.0.1:9000", target.baseUrl)
    }

    @Test
    fun `sshヘルパーでSSH接続ターゲットが正しく生成される`() {
        val target = ConnectionTarget.ssh(
            host = "raspi1.local",
            port = 2222,
            user = "pi",
            authMethod = ConnectionTarget.SshAuthMethod.PASSWORD,
            password = "pass",
            remoteRoot = "/home/pi/workspace",
            name = "Raspberry Pi",
        )
        assertEquals(TargetType.SSH, target.type)
        assertEquals("raspi1.local", target.sshHost)
        assertEquals(2222, target.sshPort)
        assertEquals("pi", target.sshUser)
        assertEquals("Raspberry Pi", target.displayName)
        assertEquals(ConnectionTarget.SshAuthMethod.PASSWORD, target.sshAuthMethod)
        assertEquals("/home/pi/workspace", target.sshRemoteRoot)
    }

    @Test
    fun `JSONシリアライズとデシリアライズでSSH設定も含めて正しく復元できる`() {
        val target = ConnectionTarget.ssh(
            host = "ssh.kawamonn.com",
            port = 22,
            user = "ubuntu",
            authMethod = ConnectionTarget.SshAuthMethod.KEY,
            privateKey = "-----BEGIN OPENSSH PRIVATE KEY-----\ntest\n-----END OPENSSH PRIVATE KEY-----", // guard:ignore
            remoteRoot = "~/src",
        )

        val json = target.toJson()
        val restored = ConnectionTarget.fromJson(json)

        assertNotNull(restored)
        assertEquals(TargetType.SSH, restored?.type)
        assertEquals("ssh.kawamonn.com", restored?.sshHost)
        assertEquals("ubuntu", restored?.sshUser)
        assertEquals(ConnectionTarget.SshAuthMethod.KEY, restored?.sshAuthMethod)
        assertEquals(target.sshPrivateKey, restored?.sshPrivateKey)
        assertEquals("~/src", restored?.sshRemoteRoot)
    }

    @Test
    fun `複数ターゲットのリストをJSONに保存復元できる`() {
        val list = listOf(
            ConnectionTarget.pocketLinux("token-a"),
            ConnectionTarget("http://server.local:8765", "token-b", name = "PC"),
            ConnectionTarget.ssh("raspi1", user = "pi"),
        )

        val json = ConnectionTarget.listToJson(list)
        val restored = ConnectionTarget.listFromJson(json)

        assertEquals(3, restored.size)
        assertEquals(TargetType.POCKET_LINUX, restored[0].type)
        assertEquals(TargetType.CUSTOM_SERVER, restored[1].type)
        assertEquals(TargetType.SSH, restored[2].type)
    }

    @Test
    fun `不正なJSONのfromJsonはnullを返す`() {
        assertNull(ConnectionTarget.fromJson("{invalid-json"))
        assertEquals(emptyList<ConnectionTarget>(), ConnectionTarget.listFromJson("{invalid"))
    }
    @Test
    fun `Google ドライブ直結はIDEを最初に開き中継サーバーを使う`() {
        val target = ConnectionTarget.googleDrive("/code//pocket-dev/").copy(baseUrl = "http://127.0.0.1:40000", token = "t")
        assertEquals(TargetType.GOOGLE_DRIVE, target.type)
        assertEquals("code/pocket-dev", target.driveRoot)
        assertTrue(target.usesLocalBridge)
        assertEquals("http://127.0.0.1:40000/ide.html?token=t", target.startUrl)
        assertEquals("マイドライブ/code/pocket-dev", target.locationLabel)
        assertEquals("Google Drive: マイドライブ/code/pocket-dev", target.displayName)
    }

    @Test
    fun `マイドライブ全体の表示名`() {
        val target = ConnectionTarget.googleDrive("")
        assertEquals("", target.driveRoot)
        assertEquals("マイドライブ", target.locationLabel)
        assertEquals("Google Drive: マイドライブ", target.displayName)
    }

    @Test
    fun `ターミナルのある接続先は最初にターミナルを開く`() {
        val target = ConnectionTarget.pocketLinux("abc")
        assertFalse(target.usesLocalBridge)
        assertEquals("${target.baseUrl}/?token=abc", target.startUrl)
        assertTrue(ConnectionTarget.ssh("raspi1").usesLocalBridge)
    }

    @Test
    fun `Google ドライブ直結の保存と、driveRootの無い古い保存の読み込み`() {
        val restored = ConnectionTarget.fromJson(ConnectionTarget.googleDrive("a/b").toJson())
        assertEquals(TargetType.GOOGLE_DRIVE, restored?.type)
        assertEquals("a/b", restored?.driveRoot)

        val old = ConnectionTarget.fromJson("""{"baseUrl":"http://pc:8765","token":"x","type":"CUSTOM_SERVER"}""")
        assertEquals("", old?.driveRoot)
    }
}
