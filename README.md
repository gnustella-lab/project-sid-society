# Project Sid Society

**Versão atual:** 0.2.1

MVP jogável inspirado no Project Sid, implementado em **Minecraft 1.20.1 + Forge 47.4.22 + Java 17**.

O mod transforma aldeões vanilla em agentes persistentes de uma pequena sociedade. Ele não tenta reproduzir a escala de 500 ou 1.000 agentes do artigo original. O objetivo da versão 0.2.1 é manter um laboratório pequeno, observável e testável dentro do Minecraft, com assembleia autônoma para propostas de imposto e hardening de persistência e execução.

## O que já funciona

- agentes persistentes registrados por UUID no `SavedData` do mundo;
- nomes, personalidades, objetivos e papéis sociais;
- papéis de fazendeiro, minerador, construtor, comerciante, guardião, explorador, sacerdote e organizador;
- seleção de papel por traços da personalidade, com fallback determinístico;
- decisões periódicas no `ServerTickEvent`;
- navegação pelo mundo;
- colheita de plantações maduras;
- mineração simples de carvão e ferro próximos;
- construção de tochas;
- relações positivas entre agentes próximos;
- imposto virtual e tesouro comunitário;
- propostas autônomas de alteração do imposto;
- votação determinística por maioria entre os agentes;
- constituição persistente, modificável pelo servidor;
- memes culturais persistentes;
- religião do Espaguete e conversões entre agentes;
- comunicação de eventos importantes no chat;
- planejador LLM OpenAI-compatible opcional e assíncrono;
- fallback local que funciona sem API, sem token e sem internet;
- 13 testes JUnit do núcleo social e 3 GameTests Forge.

## Como compilar

```bash
cd /home/mello/project-sid-mod
./gradlew test
./gradlew build
```

O artefato fica em:

```text
build/libs/projectsid-0.2.1.jar
```

Para testar com o cliente de desenvolvimento:

```bash
./gradlew runClient
```

Para executar os GameTests Forge:

```bash
./gradlew runGameTestServer
```

## Uso no jogo

Instale o Forge 1.20.1 no cliente ou servidor e copie o jar para a pasta `mods`.

Depois, com permissão de operador:

```text
/sid seed
/sid start
/sid status
/sid list
/sid constitution
/sid governance
```

Comandos administrativos adicionais:

```text
/sid spawn Ada MINER
/sid tax set 10
/sid propose tax 25
/sid meme festival da colheita
/sid convert Ada
/sid stop
/sid clear
```

`/sid seed` cria uma aldeia inicial com oito agentes, um de cada papel principal, e já inicia a sociedade. O estado social é global e autoritativo no Overworld. O comando não duplica uma sociedade já semeada, sendo necessário usar `/sid clear` antes de uma nova semeadura. Os aldeões exibem o formato:

```text
Nome | Papel
```

A simulação toma uma decisão a cada 100 ticks, aproximadamente cinco segundos. A cada 600 ticks, aproximadamente 30 segundos, agentes organizadores podem propor uma alteração do imposto com base no tesouro comunitário. Os demais agentes votam de forma determinística de acordo com seus papéis, e uma maioria estrita aprova ou rejeita a proposta. O imposto ainda é virtual nesta versão, calculado sobre uma base conceitual de 100 unidades por agente, sem saldo ou mercado baseado em inventário. O tesouro, as propostas ativas e os votos são salvos no mundo; saves legados e schemas futuros recebem tratamento seguro.

## Planejador LLM opcional

Por padrão, o mod usa o fallback determinístico e não faz requisições externas. Para ativar o planejador remoto, edite o arquivo gerado em:

```text
config/projectsid-common.toml
```

Altere:

```toml
[llm]
enabled = true
endpoint = "http://127.0.0.1:11434/v1/chat/completions"
model = "llama3.1:8b"
timeoutMs = 5000
```

O endpoint precisa aceitar o formato `/v1/chat/completions`. O token, se necessário, é lido somente da variável de ambiente `SID_API_KEY`. Ele não é salvo no repositório, no arquivo de configuração ou no mundo.

O planejador solicita apenas uma decisão estruturada:

```text
ROLE=...
GOAL=...
SAY=...
MEME=...
PREACH=true|false
```

As respostas chegam fora do thread do servidor e só são aplicadas no próximo tick. Há limite de 32 requisições pendentes para evitar que uma sociedade grande bloqueie ou sobrecarregue o servidor.

## Arquitetura

```text
Forge ServerTickEvent
        |
        v
SidAgentManager
        |
        +-- percepção limitada do mundo
        +-- decisões e ações por papel
        +-- relações e cultura
        +-- imposto e tesouro
        +-- assembleias, propostas e votação
        +-- planejador local ou LLM remoto
        |
        v
SidSavedData -> SocietyState -> AgentProfile
```

O núcleo em `dev.gnustella.projectsid.sim` não depende de classes Minecraft. Isso permite testar regras como imposto, papéis, memes e conversão com JUnit. A camada `world` faz a ponte entre essas regras e aldeões, blocos, navegação e persistência NBT.

## Limitações conhecidas

Este é um MVP, não uma reprodução integral do Project Sid.

- aldeões vanilla são usados como corpo dos agentes, não existe ainda uma entidade customizada;
- percepção é limitada a blocos e entidades próximos, sem visão multimodal;
- comércio ainda é representado por eventos virtuais, não por uma economia com inventários, saldos e preços;
- propostas de imposto e votos são autônomos, mas a constituição textual ainda é derivada da taxa aprovada;
- o planejador LLM não mantém uma janela longa de conversa por enquanto;
- não há interface gráfica para observar memória e relações;
- a escala recomendada para esta versão é de poucos agentes ou uma aldeia pequena;
- comportamento emergente não é garantido e deve ser medido nos logs e no estado salvo.

As próximas etapas naturais são inventário real, preços e mercado, memória episódica resumida, observação estruturada do entorno, múltiplas aldeias, conflitos e uma entidade customizada com animações próprias.
