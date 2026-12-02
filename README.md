# Urna Cidadã

Aplicação acadêmica em Java 17 com interface Swing e persistência no Cloud Firestore.

## Preparação

1. Configure o Firebase Admin SDK e coloque a credencial em `credencial/urna-cidada.json` na raiz do projeto. O diretório `credencial/` está ignorado pelo Git; não envie essa chave ao repositório.
2. Crie documentos na coleção `cargos`. Cada documento deve conter `nome`, `digitos`, `tipo`, `ordem` e uma lista `candidatos`.
3. Inicie `app.App` pela IDE com a raiz do projeto como diretório de execução.

Exemplo de documento de cargo:

```json
{
  "nome": "Vereador",
  "digitos": 5,
  "tipo": "proporcional",
  "ordem": 0,
  "candidatos": [
    { "nome": "Nome do candidato", "numero": 12345, "partido": "ABC" }
  ]
}
```

Use `majoritario` ou `proporcional` no campo `tipo`. A ordem explícita define a sequência da votação; documentos antigos sem `ordem` são ordenados por quantidade de dígitos decrescente e, em caso de empate, pelo ID do documento. `FirebaseService.salvarCargo(cargo, ordem)` grava o cargo e sua lista de candidatos nesse formato.

Para guardar fotos dentro do projeto, coloque os arquivos na pasta `src/main/resources/fotos-candidatos/`. No Firestore, configure o campo `fotoUrl` do candidato com o caminho relativo, por exemplo `fotos-candidatos/ana-silva.jpg`. O arquivo é incluído no JAR e no pacote do pendrive. Também é possível adicionar fotos depois da montagem colocando-as na pasta `fotos-candidatos/` ao lado do arquivo de execução e usando o mesmo caminho no Firestore. URLs HTTP ou HTTPS continuam aceitas. Sem `fotoUrl`, a urna mostra um espaço reservado. A interface também mostra a etapa atual e oferece a opção **Mostrar foto do candidato**.

Cada confirmação cria um documento novo na coleção `votos`, com cargo, número digitado, situação do voto e horário do servidor. A tela só passa ao próximo cargo depois que o Firestore confirma a gravação.

Cada clique nas teclas numéricas reproduz um som curto carregado de `src/main/resources/sons/tecla.wav`.

## Apuração de votos

Ao concluir as etapas de um eleitor, use **APURAR VOTOS** para abrir a tabela de resultados. Ela mostra a quantidade por candidato, além dos votos válidos, brancos, nulos e do total de cada cargo. **ATUALIZAR CONTAGEM** consulta novamente a coleção `votos`.

A apuração inclui todos os documentos já existentes em `votos`, inclusive registros de testes e votações anteriores. Para uma apuração isolada por eleição, use uma coleção/projeto Firestore separado para cada eleição; os registros atuais ainda não possuem um identificador de eleição.

## Testes

Execute `mvn test` para rodar os testes de unidade do controlador, das regras dos cargos e da apuração.

## Executar pelo pendrive no Windows

O projeto inclui `montar-pendrive.ps1`, que cria uma pasta portátil com runtime Java incluído, e `Executar-Urna-Pendrive.bat`, que inicia a urna. No computador de montagem, tenha Maven e JDK 17 ou superior instalados e execute na raiz do projeto:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\montar-pendrive.ps1
```

O pacote será criado em `dist/Urna-Cidada-Pendrive`. Copie `credencial/urna-cidada.json` manualmente para a subpasta `credencial` do pacote, copie a pasta inteira para o pendrive e abra `Executar-Urna-Pendrive.bat`. As fotos ficam em `fotos-candidatos/`, ao lado do arquivo de execução. O computador que usar o pendrive precisa estar conectado à internet, mas não precisa ter Java instalado. A pasta e o runtime gerados são para Windows. A chave Firebase dá acesso ao banco; guarde o pendrive com cuidado e não compartilhe essa credencial.


Mensagem secreta. 
Consulte a [documentação oficial][docs].

[docs]: https://exemplo.com

