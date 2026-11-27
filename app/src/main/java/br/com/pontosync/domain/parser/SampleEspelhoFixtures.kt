package br.com.pontosync.domain.parser

/**
 * Fixtures extraídas dos 5 espelhos de ponto reais (.docs/ESPELHO_PONTO_6_2026.pdf a 10_2026.pdf)
 * para importação rápida / demonstração offline.
 */
object SampleEspelhoFixtures {

    val MAIO_2026 = """
        ESPELHO DE PONTO
        Empregador Instituicao Exemplo Ltda Chefia
        CNPJ 00.000.000/0001-00 Inscrição ISENTO
        Endereço RUA EXEMPLO, 100 - CENTRO - CIDADE - SP - 00000-000
        Colaborador Colaborador Exemplo
        Cargo Monitor de Educacao Profissional - 16h
        Data 19/05/2026 Tipo Colaborador Funcionario Clt
        Regime Mensalista
        Departamento Fra - Redes e Infra Estrutura
        Local FRAREDE - Fra - Redes e Infra Estrutura
        Escala Turm Data Data Horári Entrad Interva Retorn Saída Intervalo
        P0032 - Escala P0032 - Mensalista 1 19/05/2026 31/08/2026 17813 18:30 22:26 Obrigatório
        P0032 - Escala P0032 - Mensalista 1 19/05/2026 31/08/2026 11395 13:30 17:30 Obrigatório
        DATA Entrada Interval Retorn Saída 5.a M. 6.a M. 7.a M. 8.a M. Observação
        19/05/2026 Ter TRA 18:30 22:37
        20/05/2026 Qua TRA 18:25 22:38
        21/05/2026 Qui TRA 13:24 17:39
        22/05/2026 Sex TRA 18:29 22:37
        23/05/2026 Sáb COM Compensado
        24/05/2026 Dom DSR Descanso
        25/05/2026 Seg COM 14:12 15:22
        26/05/2026 Ter TRA 18:17 22:36
        27/05/2026 Qua TRA 18:11 22:36
        28/05/2026 Qui TRA 12:59 18:04
        29/05/2026 Sex TRA 17:44 22:30
        30/05/2026 Sáb COM Compensado
        31/05/2026 Dom DSR Descanso
        Verba Horas
        V003 - Salario 31 : 35
        V171 - Adicional Noturno 04 : 04
        V154 - Hora Extra 100% 04 : 41
        CPF 000.000.000-00
        CONFIRMAÇÃO DE ACEITE DIGITAL REALIZADO EM 01/07/2026 19:06:00
    """.trimIndent()

    val JUNHO_2026 = """
        ESPELHO DE PONTO
        Empregador Instituicao Exemplo Ltda Chefia
        CNPJ 00.000.000/0001-00 Inscrição ISENTO
        Colaborador Colaborador Exemplo
        Cargo Monitor de Educacao Profissional - 16h
        Data 19/05/2026 Tipo Colaborador Funcionario Clt
        CPF 000.000.000-00
        Departamento Fra - Redes e Infra Estrutura
        Local FRAREDE - Fra - Redes e Infra Estrutura
        Escala Turm Data Data Horári Entrad Interva Retorn Saída Intervalo
        P0032 - Escala P0032 - Mensalista 1 19/05/2026 31/08/2026 17813 18:30 22:26 Obrigatório
        P0032 - Escala P0032 - Mensalista 1 19/05/2026 31/08/2026 11395 13:30 17:30 Obrigatório
        DATA Entrada Interval Retorn Saída 5.a M. 6.a M. 7.a M. 8.a M. Observação
        01/06/2026 Seg COM Compensado
        02/06/2026 Ter TRA 18:07 22:33
        03/06/2026 Qua TRA 18:06 22:29
        04/06/2026 CORPUS CHRISTI Qui TRA
        05/06/2026 Compensação Sex TRA Compensação
        06/06/2026 Sáb COM Compensado
        07/06/2026 Dom DSR Descanso
        08/06/2026 Seg COM Compensado
        09/06/2026 Ter TRA 18:05 22:35
        10/06/2026 Qua TRA 18:20 22:36
        11/06/2026 Qui TRA 13:12 17:41
        12/06/2026 Sex TRA 18:28 22:37
        13/06/2026 Sáb COM Compensado
        14/06/2026 Dom DSR Descanso
        15/06/2026 Seg COM Compensado
        16/06/2026 Ter TRA 18:16 22:34
        17/06/2026 Qua TRA 18:16 22:36
        18/06/2026 Qui TRA 18:03 22:41
        19/06/2026 Sex TRA 18:01 20:28 Suspensão Jogo brasil
        20/06/2026 Sáb COM Compensado
        21/06/2026 Dom DSR Descanso
        22/06/2026 Seg COM 13:35 17:30
        23/06/2026 Ter TRA 18:03 22:33
        24/06/2026 Suspensão Jogo Brasil Qua TRA Suspensão Jogo Brasil
        25/06/2026 Qui TRA 13:04 17:39
        26/06/2026 Sex TRA 18:11 22:29
        27/06/2026 Sáb COM Compensado
        28/06/2026 Dom DSR Descanso
        29/06/2026 Seg COM Compensado
        30/06/2026 Ter TRA 18:02 22:35
        Verba Horas
        V003 - Salario 49 : 17
        D036 - Atrasos 04 : 01
        V171 - Adicional Noturno 07 : 11
        V154 - Hora Extra 100% 14 : 21
        C300 - Faltas Abonadas - Ponto 05 : 51
        C502 - Compensacao 03 : 55
        CONFIRMAÇÃO DE ACEITE DIGITAL REALIZADO EM 04/08/2026 14:25:04
    """.trimIndent()

    val JULHO_2026 = """
        ESPELHO DE PONTO
        Empregador Instituicao Exemplo Ltda Chefia
        CNPJ 00.000.000/0001-00 Inscrição ISENTO
        Colaborador Colaborador Exemplo
        Cargo Monitor de Educacao Profissional - 16h
        Data 19/05/2026 Tipo Colaborador Funcionario Clt
        CPF 000.000.000-00
        Departamento Fra - Redes e Infra Estrutura
        Local FRAREDE - Fra - Redes e Infra Estrutura
        Escala Turm Data Data Horári Entrad Interva Retorn Saída Intervalo
        P0032 - Escala P0032 - Mensalista 1 19/05/2026 31/08/2026 17813 18:30 22:26 Obrigatório
        P0032 - Escala P0032 - Mensalista 1 19/05/2026 31/08/2026 11395 13:30 17:30 Obrigatório
        DATA Entrada Interval Retorn Saída 5.a M. 6.a M. 7.a M. 8.a M. Observação
        01/07/2026 Qua TRA 18:25 22:36
        02/07/2026 Qui TRA 13:07 17:35
        03/07/2026 Sex TRA 15:54 20:42
        04/07/2026 Sáb COM Compensado
        05/07/2026 Dom DSR Descanso
        06/07/2026 Seg COM Compensado
        07/07/2026 Ter TRA 18:02 22:35
        08/07/2026 Qua TRA 18:12 22:34
        09/07/2026 REVOLUCAO CONSTITUCIO Qui TRA
        10/07/2026 Compensação Sex TRA Compensação
        11/07/2026 Sáb COM Compensado
        12/07/2026 Dom DSR Descanso
        13/07/2026 Seg COM 14:00 17:41 18:46 22:36 Troca de Escala S/ Vale Extra Troca17/07
        14/07/2026 Ter TRA 18:06 22:33
        15/07/2026 Qua TRA 18:13 22:41
        16/07/2026 Qui TRA 17:59 22:39
        17/07/2026 Troca de Escala/Horari Sex TRA Troca de Escala/Horario Troca 13/07
        18/07/2026 Sáb COM Compensado
        19/07/2026 Dom DSR Descanso
        20/07/2026 Seg COM 13:39 17:42 18:35 22:34 Troca de Escala S/ Vale Extra Troca 24/07
        21/07/2026 Ter TRA 18:11 22:34
        22/07/2026 Qua TRA 18:11 22:34
        23/07/2026 Qui TRA 18:20 22:39
        24/07/2026 Troca de Escala/Horari Sex TRA Troca de Escala/Horario Troca 20/07
        25/07/2026 Sáb COM Compensado
        26/07/2026 Dom DSR Descanso
        27/07/2026 Seg COM 18:06 22:40
        28/07/2026 Ter TRA 18:02 22:34
        29/07/2026 Qua TRA 18:02 22:32
        30/07/2026 Qui TRA 18:27 22:35
        31/07/2026 Sex TRA 15:27 19:30
        Verba Horas
        V003 - Salario 42 : 35
        D036 - Atrasos 16 : 39
        V171 - Adicional Noturno 10 : 13
        V154 - Hora Extra 100% 43 : 36
        C502 - Compensacao 11 : 47
        C503 - Servico Externo 07 : 55
        CONFIRMAÇÃO DE ACEITE DIGITAL REALIZADO EM 01/09/2026 09:22:45
    """.trimIndent()

    val AGOSTO_2026 = """
        ESPELHO DE PONTO
        Empregador Instituicao Exemplo Ltda Chefia
        CNPJ 00.000.000/0001-00 Inscrição ISENTO
        Colaborador Colaborador Exemplo
        Cargo Monitor de Educacao Profissional - 16h
        Data 19/05/2026 Tipo Colaborador Funcionario Clt
        CPF 000.000.000-00
        Departamento Fra - Redes e Infra Estrutura
        Local FRAREDE - Fra - Redes e Infra Estrutura
        Escala Turm Data Data Horári Entrad Interva Retorn Saída Intervalo
        P0032 - Escala P0032 - Mensalista 1 19/05/2026 31/08/2026 17813 18:30 22:26 Obrigatório
        P0032 - Escala P0032 - Mensalista 1 19/05/2026 31/08/2026 11395 13:30 17:30 Obrigatório
        DATA Entrada Interval Retorn Saída 5.a M. 6.a M. 7.a M. 8.a M. Observação
        01/08/2026 Sáb COM Compensado
        02/08/2026 Dom DSR Descanso
        03/08/2026 Seg COM Compensado
        04/08/2026 Ter TRA 13:52 18:02
        05/08/2026 Qua TRA 18:13 22:37
        06/08/2026 Qui TRA 13:08 17:32
        07/08/2026 Sex TRA 18:01 22:32
        08/08/2026 Sáb COM Compensado
        09/08/2026 Dom DSR Descanso
        10/08/2026 Seg COM Compensado
        11/08/2026 Ter TRA 13:41 17:32
        12/08/2026 Qua TRA 17:34 22:26
        13/08/2026 Qui TRA 13:07 17:47
        14/08/2026 Sex TRA 18:02 22:34
        15/08/2026 Sáb COM Compensado
        16/08/2026 Dom DSR Descanso
        17/08/2026 Seg COM Compensado
        18/08/2026 Ter TRA 13:30 17:53
        19/08/2026 Qua TRA 18:14 22:39
        20/08/2026 Qui TRA 13:10 17:36
        21/08/2026 Sex TRA 18:02 22:33
        22/08/2026 Sáb COM Compensado
        23/08/2026 Dom DSR Descanso
        24/08/2026 Seg COM Compensado
        25/08/2026 Ter TRA 18:22 22:34
        26/08/2026 Qua TRA 18:22 22:35
        27/08/2026 Qui TRA 13:17 17:55
        28/08/2026 Sex TRA 18:12 22:05
        29/08/2026 Sáb COM Compensado
        30/08/2026 Dom DSR Descanso
        31/08/2026 Seg COM 18:12 22:36
        Verba Horas
        V003 - Salario 51 : 02
        D036 - Atrasos 12 : 08
        V171 - Adicional Noturno 05 : 49
        V154 - Hora Extra 100% 23 : 23
        CONFIRMAÇÃO DE ACEITE DIGITAL REALIZADO EM 02/10/2026 15:59:14
    """.trimIndent()

    val SETEMBRO_2026 = """
        ESPELHO DE PONTO
        Empregador Instituicao Exemplo Ltda Chefia
        CNPJ 00.000.000/0001-00 Inscrição ISENTO
        Colaborador Colaborador Exemplo
        Cargo Monitor de Educacao Profissional - 30h
        Data 19/05/2026 Tipo Colaborador Funcionario Clt
        CPF 000.000.000-00
        Departamento Fra - Redes e Infra Estrutura
        Local FRAREDE - Fra - Redes e Infra Estrutura
        Escala Turm Data Data Horári Entrad Interva Retorn Saída Intervalo
        P1383 - Escala P1383 - Mensalista 1 01/09/2026 17813 18:30 22:26 Obrigatório
        P1383 - Escala P1383 - Mensalista 1 01/09/2026 20033 13:30 17:30 18:30 22:26 Não
        P1383 - Escala P1383 - Mensalista 1 01/09/2026 11395 13:30 17:30 Obrigatório
        P1383 - Escala P1383 - Mensalista 1 01/09/2026 3364 16:15 18:45 19:00 22:26 Não
        DATA Entrada Interval Retorn Saída 5.a M. 6.a M. 7.a M. 8.a M. Observação
        01/09/2026 Ter TRA 13:11 17:30 18:30 22:34
        02/09/2026 Qua TRA 16:41 22:37
        03/09/2026 Qui TRA 13:18 17:38
        04/09/2026 Sex TRA 15:58 18:45 19:00 22:35
        05/09/2026 Sáb COM Compensado
        06/09/2026 Dom DSR Descanso
        07/09/2026 INDEPENDENCIA DO Seg TRA
        08/09/2026 Ter TRA 13:15 17:30 18:30 22:37
        09/09/2026 Qua TRA 18:04 22:33
        10/09/2026 Qui TRA 13:10 17:30
        11/09/2026 Sex TRA 16:09 18:45 19:00 22:31
        12/09/2026 Sáb COM Compensado
        13/09/2026 Dom DSR Descanso
        14/09/2026 Seg TRA 13:16 17:30 18:30 22:35
        15/09/2026 Ter TRA 13:19 17:30 18:30 22:39
        16/09/2026 Qua TRA 18:05 22:31
        17/09/2026 Qui TRA 13:13 17:38
        18/09/2026 Sex TRA 15:53 18:45 19:00 22:30
        19/09/2026 Sáb COM Compensado
        20/09/2026 Dom DSR Descanso
        21/09/2026 Seg TRA 13:13 17:30 18:30 22:30
        22/09/2026 Ter TRA 13:30 17:30 18:30 22:39
        23/09/2026 Qua TRA 18:05 22:40
        24/09/2026 Qui TRA 13:07 18:14
        25/09/2026 Sex TRA 15:59 18:45 19:00 22:19
        26/09/2026 Sáb COM Compensado
        27/09/2026 Dom DSR Descanso
        28/09/2026 Seg TRA 13:07 17:30 18:30 22:37
        29/09/2026 Ter TRA 13:11 17:30 18:30 22:38
        30/09/2026 Qua TRA 18:06 22:36
        Verba Horas
        V003 - Salario 122 : 44
        D036 - Atrasos 00 : 07
        V171 - Adicional Noturno 11 : 03
        V154 - Hora Extra 100% 10 : 48
        CONFIRMAÇÃO DE ACEITE DIGITAL REALIZADO EM 02/11/2026 08:11:02
    """.trimIndent()

    val ALL_SAMPLES: List<Pair<String, String>> = listOf(
        "05/2026 (Maio - 16h)" to MAIO_2026,
        "06/2026 (Junho - 16h)" to JUNHO_2026,
        "07/2026 (Julho - 16h)" to JULHO_2026,
        "08/2026 (Agosto - 16h)" to AGOSTO_2026,
        "09/2026 (Setembro - 30h)" to SETEMBRO_2026
    )
}
