Pessoal:
App Client ID: 			upib8hd6vp7jfi91ad5r7sgih
User Pool ID: 			sa-east-1_FzTa8L2CS
Identity Pool ID: 		sa-east-1:bb11cb91-1b67-4ae9-b5c8-40d9fc3e2271

CPQD:
App Client ID:		5ja428nbomvdj161da5jf1avf4
User Pool ID:		sa-east-1_NN1TYbEPf
Identity Pool ID: 	sa-east-1:8fe5f036-6a98-4698-b7e1-035e3626002e

## Passo 1: Crir o User Pool
Na página inicial do Cognito, mude para a aba User pools:

1) Defina o Application Type como Mobile app.
2) Defina um nome para a aplicação (ex: WebRTC)
3) Marque a opção 'e-mail' em configurations options
4) Clique em "Create user directory"
5) Acesse a User Pools que acabou de criar
	- Copie a User Pool ID que aparece bem na primeira tela
	- Na sidebard, clique em App Clients, copie o Client ID do App que aparecer

## Passo 2: Criar o Identity Pool (O vínculo com o Kinesis)
Na página inicial do Cognito, mude para a aba Identity pools:

1) Clique em Create identity pool.
2) Configure identity pool trust:
	- Marque Authenticated access.
	- Em Authenticated identity sources, marque Amazon Cognito user pool e clique em Next.
3) Configure permissions:
	- Escolha Create a new IAM role.
	- Dê um nome para a role (ex: WebRTCIAM) e clique em Next.
4) Connect identity providers:
	- Cole o User pool ID e o App client ID que você salvou no Passo 1. Clique em Next.
5) Configure properties:
	- Dê um nome para o Identity Pool (ex: WebRTCIdentityPool) e clique em Next.
6) Revise e clique em Create identity pool.
7) Salve no bloco de notas: Copie o Identity pool ID gerado (ex: sa-east-1:xxxx-xxxx...).

## Passo 3: Liberar o acesso ao Vídeo (IAM)

1) Abra o console do IAM na AWS.
2) No menu esquerdo, clique em Roles (Funções).
3) Busque pela role que você criou (ex: WebRTCIAM) e clique nela.
4) Clique em Add permissions -> Attach policies.
5) Busque por AmazonKinesisVideoStreamFullAccess, marque a caixinha dela e clique em Add permissions no final da página.

## Para adicionar a biblioteca do WebRTC, abra o arquivo build.gradle e insira o seguinte
```conf
dependencies {
	implementation 'io.github.webrtc-sdk:android:144.7559.09'
}
```

> Arquivo app/src/main/res/raw
```json
{
  "Version": "1.0",
  "CredentialsProvider": {
    "CognitoIdentity": {
      "Default": {
        "PoolId": "sa-east-1:bb11cb91-1b67-4ae9-b5c8-40d9fc3e2271",
        "Region": "sa-east-1"
      }
    }
  },
  "IdentityManager": {
    "Default": {}
  },
  "CognitoUserPool": {
    "Default": {
      "AppClientSecret": "abcdefghijklmnopqrstuvwxyz0123456789abcdefghijklmno",
      "AppClientId": "upib8hd6vp7jfi91ad5r7sgih",
      "PoolId": "sa-east-1_FzTa8L2CS",
      "Region": "sa-east-1"
    }
  }
}
```

Senhas
[WiFi] Conectividade_SalaCliente, cpqd&oran
[RioJurema] rio_jurema, cpqd&ric


1) [CONFIRMADO	] 5G privativo 	<--> WiFi-CPQD 		=> P2P 		(celular da shieldbox e o meu celular no WiFi)
2) [CONFIRMADO	] 5G privativo 	<--> 4G público 	=> TURN 	(celular da shieldbox e o meu celular no 4G)
3) [CONFIRMADO	] 5G privativo 	<--> 5G privativo 	=> P2P	 	(os dois celulares da shieldbox)
4) [CONFIRMADO	] WiFi-CPQD 	<--> WiFi-CPQD 		=> P2P	 	(meu celular e meu tablet no WiFi)
5) [CONFIRMADO	] 5G público 	<--> WiFi-CPQD 		=> P2P 		(celular da minha esposa (ou tablet com 5G roteado do iPhone) e o meu celular no WiFi)
6) [CONFIRMADO	] 5G público 	<--> 4G público 	=> P2P 		(celular da minha esposa (ou tablet com 5G roteado do iPhone) e o meu celular no 4G)
7) [CONFIRMADO	] 4G público 	<--> WiFi-CPQD 		=> TURN 	(meu celular no 4G e o meu tablet no WiFi)

Mudei a estrutura do json, não tenho mais o connectionState, elapsedMs e packetLossPercent (agora o javascript precisa calcular essa porcentagem). Além disso, os contadores sempre começam zerados no começo da análise.