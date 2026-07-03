App Client ID: 	upib8hd6vp7jfi91ad5r7sgih
User Pool ID: 			sa-east-1_FzTa8L2CS
Identity Pool ID: 		sa-east-1:bb11cb91-1b67-4ae9-b5c8-40d9fc3e2271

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