package com.stackrivet.asset.config;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.stackrivet.asset.storage.StorageAdapter;
import com.stackrivet.asset.storage.local.LocalStorageAdapter;
import com.stackrivet.asset.storage.oss.AliyunOssStorageAdapter;
import com.stackrivet.asset.storage.s3.S3CompatibleStorageAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

/**
 * Wires the {@link StorageAdapter} bean from {@link AssetProperties#getStorageType()}.
 *
 * <p>Every downstream caller depends on the {@link StorageAdapter} interface, not the impl,
 * so switching backend is a config change:
 * <ul>
 *   <li>{@code local} → {@link LocalStorageAdapter} (single-node dev/demo);</li>
 *   <li>{@code s3} → {@link S3CompatibleStorageAdapter} (AWS SDK v2 — AWS S3 or MinIO);</li>
 *   <li>{@code aliyun_oss} → {@link AliyunOssStorageAdapter} (native aliyun-sdk-oss — the
 *       reference Aliyun deployment's production backend).</li>
 * </ul>
 * Both object-store adapters read credentials from {@code stackrivet.asset.s3.*}
 * (endpoint + access-key-id + secret-access-key); region/path-style apply to S3 only.
 */
@Configuration
@EnableConfigurationProperties(AssetProperties.class)
public class AssetConfig {

    private static final Logger log = LoggerFactory.getLogger(AssetConfig.class);

    @Bean
    public StorageAdapter storageAdapter(AssetProperties properties) {
        String kind = properties.getStorageType();
        return switch (kind == null ? "local" : kind.toLowerCase()) {
            case "local" -> {
                LocalStorageAdapter adapter = new LocalStorageAdapter(properties);
                log.info("Asset storage = LocalStorageAdapter · root={} default-bucket={}",
                        adapter.getRoot(), properties.getDefaultBucket());
                yield adapter;
            }
            case "s3" -> {
                AssetProperties.S3 cfg = properties.getS3();
                log.info("Asset storage = S3CompatibleStorageAdapter · endpoint={} region={} pathStyle={} default-bucket={}",
                        cfg.getEndpoint().isBlank() ? "(aws-default)" : cfg.getEndpoint(),
                        cfg.getRegion(), cfg.isPathStyleAccess(), properties.getDefaultBucket());
                yield new S3CompatibleStorageAdapter(buildS3Client(cfg), buildPresigner(cfg), "s3");
            }
            case "aliyun_oss" -> {
                AssetProperties.S3 cfg = properties.getS3();
                log.info("Asset storage = AliyunOssStorageAdapter · endpoint={} default-bucket={}",
                        cfg.getEndpoint(), properties.getDefaultBucket());
                yield new AliyunOssStorageAdapter(buildOssClient(cfg));
            }
            default -> throw new IllegalStateException(
                    "Unknown stackrivet.asset.storage-type '" + kind + "' (expected: local | s3 | aliyun_oss).");
        };
    }

    private static S3Client buildS3Client(AssetProperties.S3 cfg) {
        var b = S3Client.builder()
                .region(Region.of(cfg.getRegion()))
                .credentialsProvider(s3Credentials(cfg))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(cfg.isPathStyleAccess()).build());
        if (!cfg.getEndpoint().isBlank()) {
            b.endpointOverride(URI.create(cfg.getEndpoint()));
        }
        return b.build();
    }

    private static S3Presigner buildPresigner(AssetProperties.S3 cfg) {
        var b = S3Presigner.builder()
                .region(Region.of(cfg.getRegion()))
                .credentialsProvider(s3Credentials(cfg))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(cfg.isPathStyleAccess()).build());
        if (!cfg.getEndpoint().isBlank()) {
            b.endpointOverride(URI.create(cfg.getEndpoint()));
        }
        return b.build();
    }

    private static StaticCredentialsProvider s3Credentials(AssetProperties.S3 cfg) {
        return StaticCredentialsProvider.create(
                AwsBasicCredentials.create(cfg.getAccessKeyId(), cfg.getSecretAccessKey()));
    }

    private static OSS buildOssClient(AssetProperties.S3 cfg) {
        // aliyun-sdk-oss: build(endpoint, accessKeyId, accessKeySecret). The S3 config block's
        // endpoint/access-key-id/secret-access-key double as the OSS credentials.
        return new OSSClientBuilder().build(cfg.getEndpoint(), cfg.getAccessKeyId(), cfg.getSecretAccessKey());
    }
}
