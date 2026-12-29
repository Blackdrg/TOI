package com.finops.platform.connectors;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.PublicKey;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.keyverifier.AcceptAllServerKeyVerifier;
import org.apache.sshd.client.keyverifier.ServerKeyVerifier;
import org.apache.sshd.client.session.ClientSession;
import org.apache.sshd.common.config.keys.KeyUtils;
import org.apache.sshd.common.digest.BuiltinDigests;
import org.apache.sshd.common.util.security.SecurityUtils;
import org.apache.sshd.sftp.client.SftpClient;
import org.apache.sshd.sftp.client.SftpClientFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * SFTP connector for custodian and broker file feeds using Apache MINA SSHD.
 * Reports "SFTP is not configured" when host/user are absent; never fakes success.
 */
@Service
public class SftpConnectorService {

    private final String host;
    private final int port;
    private final String username;
    private final String privateKeyPath;
    private final String password;
    private final String trustedHostKeySha256;

    public SftpConnectorService(
            String host, int port, String username, String privateKeyPath, String password) {
        this(host, port, username, privateKeyPath, password, "");
    }

    @Autowired
    public SftpConnectorService(
            @Value("${FINOPS_SFTP_HOST:}") String host,
            @Value("${FINOPS_SFTP_PORT:22}") int port,
            @Value("${FINOPS_SFTP_USER:}") String username,
            @Value("${FINOPS_SFTP_PRIVATE_KEY_PATH:}") String privateKeyPath,
            @Value("${FINOPS_SFTP_PASSWORD:}") String password,
            @Value("${FINOPS_SFTP_HOST_KEY_SHA256:}") String trustedHostKeySha256) {
        this.host = host;
        this.port = port;
        this.username = username;
        this.privateKeyPath = privateKeyPath;
        this.password = password;
        this.trustedHostKeySha256 = trustedHostKeySha256;
    }

    public boolean isConfigured() {
        return host != null && !host.isBlank() && username != null && !username.isBlank();
    }

    public List<String> listFiles(String remoteDir) {
        validateRemotePath(remoteDir);
        requireConfigured();
        return listFiles(host, port, username, privateKeyPath, password, remoteDir);
    }

    public byte[] downloadFile(String remotePath) {
        validateRemotePath(remotePath);
        requireConfigured();
        return downloadFile(host, port, username, privateKeyPath, password, remotePath);
    }

    public List<String> listFiles(
            String targetHost, int targetPort, String targetUser, String keyPath, String pass, String remoteDir) {
        validateRemotePath(remoteDir);
        try (SshClient client = SshClient.setUpDefaultClient()) {
            configureHostKeyVerifier(client);
            client.start();
            try (ClientSession session = connectAndAuth(client, targetHost, targetPort, targetUser, keyPath, pass);
                 SftpClient sftp = SftpClientFactory.instance().createSftpClient(session)) {
                List<String> files = new ArrayList<>();
                for (SftpClient.DirEntry entry : sftp.readDir(remoteDir)) {
                    String name = entry.getFilename();
                    if (!".".equals(name) && !"..".equals(name)) {
                        files.add(name);
                    }
                }
                return files;
            }
        } catch (Exception e) {
            throw new IllegalStateException("SFTP listFiles failed: " + e.getMessage(), e);
        }
    }

    public byte[] downloadFile(
            String targetHost, int targetPort, String targetUser, String keyPath, String pass, String remotePath) {
        validateRemotePath(remotePath);
        try (SshClient client = SshClient.setUpDefaultClient()) {
            configureHostKeyVerifier(client);
            client.start();
            try (ClientSession session = connectAndAuth(client, targetHost, targetPort, targetUser, keyPath, pass);
                 SftpClient sftp = SftpClientFactory.instance().createSftpClient(session);
                 InputStream in = sftp.read(remotePath);
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                in.transferTo(out);
                return out.toByteArray();
            }
        } catch (Exception e) {
            throw new IllegalStateException("SFTP downloadFile failed: " + e.getMessage(), e);
        }
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw new IllegalStateException("SFTP is not configured (set FINOPS_SFTP_HOST and FINOPS_SFTP_USER)");
        }
    }

    private void configureHostKeyVerifier(SshClient client) {
        if (trustedHostKeySha256 != null && !trustedHostKeySha256.isBlank()) {
            String expected = trustedHostKeySha256.trim();
            ServerKeyVerifier verifier = (session, remoteAddress, serverKey) -> {
                String actual = KeyUtils.getFingerPrint(BuiltinDigests.sha256, serverKey);
                if (!expected.equals(actual)) {
                    throw new IllegalStateException("Untrusted SFTP host key: " + actual);
                }
                return true;
            };
            client.setServerKeyVerifier(verifier);
        } else {
            throw new IllegalStateException(
                    "SFTP host key verification failed closed: FINOPS_SFTP_HOST_KEY_SHA256 must be configured");
        }
    }

    private static void validateRemotePath(String path) {
        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("SFTP path must not be blank");
        }
        String normalized = path.replace('\\', '/');
        if (normalized.contains("..")) {
            throw new IllegalArgumentException("SFTP path traversal rejected: " + path);
        }
    }

    private static ClientSession connectAndAuth(
            SshClient client, String host, int port, String user, String keyPath, String pass) throws Exception {
        ClientSession session = client.connect(user, host, port).verify(10, TimeUnit.SECONDS).getSession();
        if (keyPath != null && !keyPath.isBlank()) {
            try (InputStream is = Files.newInputStream(Path.of(keyPath))) {
                Iterable<KeyPair> keys = SecurityUtils.loadKeyPairIdentities(session, null, is, null);
                for (KeyPair kp : keys) {
                    session.addPublicKeyIdentity(kp);
                }
            }
        }
        if (pass != null && !pass.isBlank()) {
            session.addPasswordIdentity(pass);
        }
        session.auth().verify(10, TimeUnit.SECONDS);
        return session;
    }
}
