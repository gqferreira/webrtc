# Título

WebRTC com rede 5G privativa, usando os serviços Cognito e Kinessis Video Streams da AWS para estabelecer conexão P2P entre dispositivos.

# Introdução

Desenvolvemos no Centro de Compentência do Open RAN do CPQD uma POC (proof of concept) para validar a transmissão de audio e vídeo em modo P2P (peer to peer) em uma rede 5G Open RAN privativa com o objetivo de validar a viabilidade de dispositivos transmitirem audio e vídeo em tempo real sem sobrecarregar servidors centrais.

Para isso usamos os recursos do "guarda-chuvas" de protocos do padrão WebRTC (Web Real-Time Communication) por ser consolidado e padronizado pela indústria.

Para viabilizar a POC, usamos serviços da AWS (Amazon Web Services) como o Cognito para autenticação de usuários e o KVS (Amazon Kinesis Video Streams) para gerenciar as negociações de tráfego de audio e vídeo.

# Arquitetura de Validação

<div align="center">
  <img src="arquitetura.png" alt="Arquitetura" width="500">
</div>

Para realizar a Prova de Conceito (PoC) de transmissão de áudio e vídeo em modo P2P, foi utilizada uma infraestrutura como mostrado na imagem acima e detalhada como segue:

**Open RAN**: A infraestrutura de rádio de acesso foi implementada seguindo os padrões O-RAN, estruturada de forma modular por meio de suas unidades lógicas (O-CU, O-DU e O-RU). Essa arquitetura desagregada provê a conectividade sem fio privativa, garantindo a alta capacidade, flexibilidade e a baixa latência necessárias para suportar o tráfego contínuo de mídia em tempo real entre os terminais.

**Dispositivos Clientes (UEs)**: Executados a partir de dois smartphones comerciais Android conectados à rede 5G privativa. Os dispositivos atuam como as pontas da comunicação (peers), executando a aplicação cliente responsável pela captura de áudio e vídeo, autenticação segura na nuvem e processamento dos protocolos de comunicação em tempo real.

**Core 5G (5GC)**: O núcleo da rede celular atua no gerenciamento da mobilidade, segurança e roteamento de pacotes. O Plano de Controle (composto por AMF, SMF, UDM, AUSF e PCF) garante o registro dos UEs e a aplicação das políticas de rede. A UPF (User Plane Function) atua como a âncora de dados, roteando o tráfego de sinalização em direção à internet (para alcançar a AWS) e facilitando o caminho de dados de usuário, garantindo que o fluxo de mídia (áudio e vídeo) ocorra diretamente entre os UEs em modo P2P, minimizando saltos e reduzindo o atraso na comunicação.

# Fundamentação sobre o WebRTC

O grande trunfo do WebRTC é sua capacidade de estabelecer comunicação Peer-to-Peer (P2P), onde os dados de mídia trafegam diretamente entre os dispositivos finais, sem sobrecarregar servidores centrais. Para que isso aconteça em redes reais, um ecossistema de protocolos trabalha silenciosamente na Camada de Aplicação (L7).

## NAT (Network Address Translation)

A maioria dos dispositivos na internet não possui um endereço IP público exclusivo devido à escassez do IPv4. Eles operam em redes privadas (como as faixas 10.x.x.x ou 192.168.x.x) atrás de um roteador ou de uma infraestrutura de operadora celular (CGNAT).

O NAT traduz esses IPs privados internos em um único IP público para permitir a saída para a internet. O problema surge quando o dispositivo precisa receber conexões externas: o roteador/firewall bloqueia pacotes UDP arbitrários vindos de fora, impedindo o fluxo de mídia direto do WebRTC.

## STUN (Session Traversal Utilities for NAT)

O STUN é um protocolo leve utilizado para descoberta de caminhos.

Ele atua como um espelho público externo. O dispositivo interno faz uma pergunta ao servidor STUN: "Com qual IP e porta pública a minha rede me mapeou para o mundo externo?".

O servidor responde com as credenciais públicas temporárias do dispositivo. Agora, o dispositivo sabe qual é o seu "endereço de correspondência" na internet pública.

## TURN (Transversal Using Relays arrount NAT)

Em muitas redes corporativas ou redes móveis comerciais rígidas, o NAT é do tipo Simétrico (Symmetric NAT). Sob essa política, o roteador altera a porta pública mapeada para cada destino diferente e bloqueia qualquer tentativa de conexão P2P direta.

Quando isso acontece e o P2P se torna fisicamente impossível, entra o TURN:
- Ele funciona como um servidor de relay (ponte) de mídia com IP público acessível por ambas as pontas.- O remetente envia o vídeo para o servidor TURN, e este retransmite para o destinatário. Embora adicione custos de tráfego de dados e uma leve latência adicional, o TURN garante 100% de taxa de sucesso de conexão em qualquer cenário global.

## ICE (Interactive Connectivity Establishment)

O ICE é o protocolo encarregado de orquestrar todo o processo de busca do melhor caminho físico. Ele gera uma lista de caminhos possíveis (chamados de ICE Candidates):

- Host Candidates: Caminhos de rede local interna (como Wi-Fi local ou sub-redes do 5G Privativo).
- Server Reflexive Candidates (STUN): Rotas P2P externas através do IP público mapeado.
- Relayed Candidates (TURN): Rotas de backup passando por servidores de mídia.

O ICE testa todas essas rotas simultaneamente e seleciona a mais rápida e barata disponível. No caso de uma rede 5G Privativa dedicada, com o rádio e o núcleo integrados na infraestrutura do laboratório, o ICE consegue a façanha de estabelecer um Host Candidate direto, operando em P2P local com latência mínima de hardware.

# Arquitetura envolvendo os serviços da AWS

A implementação manual de servidores de sinalização, servidores STUN/TURN e gerenciamento de permissões do zero seria muito trabalhoso. A AWS resolve esta demanda integrando três pilares robustos.

## Autenticação e Autorização com Amazon Cognito
Para garantir que apenas dispositivos autorizados transmitam vídeo, a arquitetura utiliza o Amazon Cognito dividido em dois escopos:
- User Pools: Atua como o diretório de identidades do aplicativo (banco de dados de usuários e login). Ele permite o fluxo de autocadastro (self-registration) no aplicativo Android de demonstração.
- Identity Pools: Traduz o login do usuário em credenciais temporárias do AWS IAM de forma dinâmica. Através de uma IAM Role dedicada vinculada a este pool, concedemos ao aplicativo a política gerenciada `AmazonKinesisVideoStreamFullAccess`.

## O Canal de Sinalização com Amazon Kinesis Video Streams (KVS)
Antes de os celulares transmitirem mídia P2P, eles precisam trocar mensagens de controle (conhecidas como SDP - Session Description Protocol). O KVS gerencia toda a infraestrutura global de servidores de sinalização para essa troca.

A partir do momento que o app Android se autentica, ele chama as APIs do KVS para criar dinamicamente os canais de sinalização. O KVS se encarrega de conectar o dispositivo configurado como Master (quem transmite o audio e vídeo) a múltiplos dispositivos conectados como Viewers (quem recebe o feed). O KVS também provê nativamente os endpoints de STUN e TURN integrados à sua infraestrutura. 

# Fluxo da POC
O fluxo completo da POC pode ser observado na imagem abaixo:

<div align="center">
  <img src="kvs.png" alt="KVS" width="500">
</div>

- 1. Tanto o Master quanto o Viewer iniciam o aplicativo e se comunicam com o Amazon Cognito User Pool e Identity Pool para validar suas credenciais de login (ou faz o self-registration).
- 2. O Cognito, ao fornecer as credenciais temporárias aos dispositivos, associa-os às regras de autorização do IAM que garente o direito de se conectar ao serviço KVS e criar ou ler canais de sinalização.
- 3. Depois de autenticados, o Master e o Viewer usam as credenciais temporárias para se conectar ao Amazon Kinesis Video Streams (KVS). O Master envia sua proposta de mídia (SDP Offer), detalhando seus codecs e resoluções. O Viewer responde com o SDP Answer. Ambos começam a trocar seus caminhos de rede mapeados pelo ICE (ICE Candidates).
- 4. Os servidores STUN do KVS determinam quais são seus IPs públicos ou, se necessário, requisitam portas em servidores TURN (Relay) do KVS.
- 5. Se o STUN conseguiu uma rota com os IPs públicos, o fluxo de áudio e vídeo bidirecional (P2P) começa e a videoconferência funciona em tempo real.
- 6. Caso não seja possível usar os IPs públicos, o KVS oferece o servidor TURN para intermediar o tráfego.

# Conclusão
Como mostrado na imagem abaixo, foi possível estabelecer uma conexão P2P entre dois dispositivos conectados na rede 5G Open RAN privativa. O mesmo resultado foi alcançado conectando um dos dispositivos à rede Wi-Fi da EXCCON e o outro à rede 5G Open RAN privativa. Contudo, não foi possível estabelecer uma conexão P2P quando um dos dispositivos foi conectado à rede pública. Nesse caso, a conexão foi estabelecida usando o AWS TURN. A razão da falha é que a interface N6 do core 5G está conectada à rede da EXCCON, que bloqueia conexões P2P com dispositivos externos por motivos de segurança. Portanto, será necessário avaliar alternativas para casos de uso que exijam a comunicação entre um dispositivo na rede pública e outro na rede 5G Open RAN privativa.

<div align="center">
  <img src="demo.jpg" alt="demonstração" width="550">
</div>

# Referencias bibliográficas

AMAZON WEB SERVICES (AWS). **What is Amazon Kinesis Video Streams?** Seattle: AWS, [2026]. Disponível em: https://docs.aws.amazon.com/kinesisvideostreams/latest/dg/what-is-kinesis-video.html. Acesso em: 15 jul. 2026.

AMAZON WEB SERVICES (AWS). **What is Amazon Kinesis Video Streams with WebRTC?** Seattle: AWS, [2026]. Disponível em: https://docs.aws.amazon.com/kinesisvideostreams-webrtc-dg/latest/devguide/what-is-kvswebrtc.html. Acesso em: 15 jul. 2026.

AMAZON WEB SERVICES (AWS). **What is Amazon Cognito?** Seattle: AWS, [2026]. Disponível em: https://docs.aws.amazon.com/cognito/latest/developerguide/what-is-amazon-cognito.html. Acesso em: 15 jul. 2026.

AMAZON WEB SERVICES (AWS). **Amazon Kinesis Video Streams WebRTC SDK for Android.** Seattle: AWS, [2026]. Disponível em: https://docs.aws.amazon.com/kinesisvideostreams-webrtc-dg/latest/devguide/kvswebrtc-sdk-android.html. Acesso em: 15 jul. 2026.

AMAZON WEB SERVICES (AWS). **What is Amazon Kinesis Video Streams with WebRTC ingestion and storage?** Seattle: AWS, [2026]. Disponível em: https://docs.aws.amazon.com/kinesisvideostreams-webrtc-dg/latest/devguide/getting-started-ingestion.html. Acesso em: 15 jul. 2026.

EMBRAPII. **PoC da conexão P2P via WebRTC.** Comunidade Embrapii: Open Gateway for Cyber-Physical Bots, [2026]. Disponível em: https://comunidade.embrapii.org.br/c/open-gateway-for-cyber-physical-bots/poc-da-conexao-p2p-via-webrtc. Acesso em: 15 jul. 2026.

WEBRTC.ORG. **Prerequisite: Android native code - Getting the Code.** WebRTC GitHub, [2026]. Disponível em: https://webrtc.github.io/webrtc-org/native-code/android/#getting-the-code. Acesso em: 15 jul. 2026.

AMAZON WEB SERVICES (AWS). **Amazon Kinesis Video Streams WebRTC SDK for Android.** Seattle: AWS, [2026]. Disponível em: https://docs.aws.amazon.com/kinesisvideostreams-webrtc-dg/latest/devguide/kvswebrtc-sdk-android.html. Acesso em: 15 jul. 2026.

AWS LABS. **Amazon Kinesis Video Streams WebRTC SDK for C: Setup desired log level.** GitHub, [2026]. Disponível em: https://github.com/awslabs/amazon-kinesis-video-streams-webrtc-sdk-c/blob/master/README.md#setup-desired-log-level. Acesso em: 16 jul. 2026.

AMAZON WEB SERVICES (AWS). **Requisitos do Amazon Kinesis Video Streams com WebRTC.** Seattle: AWS, [2026]. Disponível em: https://docs.aws.amazon.com/pt_br/kinesisvideostreams-webrtc-dg/latest/devguide/kvswebrtc-requirements.html. Acesso em: 16 jul. 2026.