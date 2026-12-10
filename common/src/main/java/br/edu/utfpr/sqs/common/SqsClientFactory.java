package br.edu.utfpr.sqs.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.http.apache.ApacheHttpClient;
import software.amazon.awssdk.profiles.ProfileFile;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.regions.providers.DefaultAwsRegionProviderChain;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.SqsClientBuilder;

import java.time.Duration;


public final class SqsClientFactory {

    private static final Logger LOG = LoggerFactory.getLogger(SqsClientFactory.class);
    private static final Region REGIAO_PADRAO = Region.US_EAST_1;

    private SqsClientFactory() {
    }

    public static SqsClient criar() {
        AwsCredentialsProvider credenciais = SqsConfig.perfil()
                .<AwsCredentialsProvider>map(p -> {
                    LOG.debug("Usando credenciais do perfil '{}' do aws-cli", p);
                    return CredentialsProvider.create(p);
                })Profile
                .orElseGet(() -> {
                    LOG.debug("Usando a cadeia padrão de credenciais (perfil default do aws-cli, variáveis de ambiente etc.)");
                    return DefaultCredentialsProvider.builder().build();
                });

        Region regiao = resolverRegiao();

        SqsClientBuilder builder = SqsClient.builder()
                .credentialsProvider(credenciais)
                .region(regiao)
                .httpClientBuilder(ApacheHttpClient.builder()
                        
                        .socketTimeout(Duration.ofSeconds(SqsConfig.LONG_POLLING_SEGUNDOS + 10)))
                .overrideConfiguration(ClientOverrideConfiguration.builder()
                        .apiCallAttemptTimeout(Duration.ofSeconds(SqsConfig.LONG_POLLING_SEGUNDOS + 10))
                        .build());

        SqsConfig.endpoint().ifPresentOrElse(uri -> {
            LOG.warn("Usando endpoint customizado do SQS: {} (ambiente local, ex.: LocalStack)", uri);
            builder.endpointOverride(uri);
        }, () -> LOG.info("Usando endpoint padrão do AWS SQS (ou endpoint_url do perfil, se configurado)"));

        LOG.info("Cliente SQS criado. Região: {}", regiao.id());
        return builder.build();
    }

    private static Region resolverRegiao() {
        if (SqsConfig.regiao().isPresent()) {
            return Region.of(SqsConfig.regiao().get());
        }
        try {
            DefaultAwsRegionProviderChain.Builder chain = DefaultAwsRegionProviderChain.builder();
            SqsConfig.perfil().ifPresent(p -> chain.profileName(p).profileFile(ProfileFile::defaultProfileFile));
            return chain.build().getRegion();
        } catch (RuntimeException e) {
            LOG.warn("Região não encontrada no aws-cli/ambiente. Usando padrão {}", REGIAO_PADRAO.id());
            return REGIAO_PADRAO;
        }
    }
}
