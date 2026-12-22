package volvet.educahub.perfil.web;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import lombok.RequiredArgsConstructor;
import volvet.educahub.identidade.usuario.UsuarioAutenticado;
import volvet.educahub.perfil.PerfilService;
import volvet.educahub.perfil.PerfilService.LinhaAluno;
import volvet.educahub.perfil.SituacaoProfissional;
import volvet.educahub.perfil.TecnologiaService;
import volvet.educahub.turma.LinhaMatricula;
import volvet.educahub.turma.MatriculaService;
import volvet.educahub.turma.SituacaoMatricula;
import volvet.educahub.turma.Turma;
import volvet.educahub.turma.TurmaService;

/** Perfil da turma: o que os alunos declararam (resumo e lista com filtros). Só a equipe da turma. */
@Controller
@RequiredArgsConstructor
public class PerfilTurmaController {

	private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

	private final TurmaService turmas;
	private final MatriculaService matriculas;
	private final PerfilService perfis;
	private final TecnologiaService tecnologias;

	@GetMapping("/professor/turmas/{id}/perfil")
	public String exibir(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu,
			@RequestParam(required = false) Long sabe, @RequestParam(required = false) Long aprender,
			@RequestParam(required = false) SituacaoProfissional situacao, Model model) {
		Turma turma = turmas.daEquipe(id, eu.getId());
		model.addAttribute("turma", turma);
		model.addAttribute("resumo", perfis.resumoTurma(alunos(turma), sabe, aprender, situacao));
		model.addAttribute("catalogo", tecnologias.catalogo());
		model.addAttribute("situacoes", SituacaoProfissional.values());
		model.addAttribute("sabe", sabe);
		model.addAttribute("aprender", aprender);
		model.addAttribute("situacao", situacao);
		model.addAttribute("fuso", FUSO);
		return "professor/perfil-turma";
	}

	@GetMapping("/professor/turmas/{id}/perfil.csv")
	public ResponseEntity<byte[]> csv(@PathVariable Long id, @AuthenticationPrincipal UsuarioAutenticado eu) {
		Turma turma = turmas.daEquipe(id, eu.getId());
		var resumo = perfis.resumoTurma(alunos(turma), null, null, null);
		StringBuilder csv = new StringBuilder("﻿Aluno;Situação;Atuação e Nível;Tecnologias;Quer Aprender\r\n");
		for (LinhaAluno l : resumo.alunos()) {
			csv.append(celula(l.nome())).append(';').append(celula(l.situacao())).append(';').append(celula(l.atuacao()))
					.append(';').append(celula(l.tecnologias().stream().map(t -> t.nome() + " (" + t.nivel().getRotulo() + ")")
							.collect(Collectors.joining(", "))))
					.append(';').append(celula(String.join(", ", l.interesses()))).append("\r\n");
		}
		String arquivo = "perfil-" + turma.getNome().replaceAll("[^\\p{L}\\p{N}]+", "-").toLowerCase() + ".csv";
		return ResponseEntity.ok()
				.contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment().filename(arquivo, StandardCharsets.UTF_8).build().toString())
				.body(csv.toString().getBytes(StandardCharsets.UTF_8));
	}

	/** Alunos aprovados (ou, em turma encerrada, os que estavam nela no encerramento). */
	private Map<Long, String> alunos(Turma turma) {
		var situacao = turma.isAtiva() ? SituacaoMatricula.APROVADA : SituacaoMatricula.ENCERRADA;
		Map<Long, String> mapa = new LinkedHashMap<>();
		for (LinhaMatricula l : matriculas.daTurma(turma.getId(), situacao)) {
			mapa.put(l.matricula().getUsuarioId(), l.nome());
		}
		return mapa;
	}

	/** Mesmo cuidado do CSV de desempenho: aspas para ";" e prefixo para não virar fórmula. */
	static String celula(String valor) {
		if (valor == null) {
			return "";
		}
		String v = valor;
		if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
			v = "'" + v;
		}
		if (v.contains(";") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
			v = "\"" + v.replace("\"", "\"\"") + "\"";
		}
		return v;
	}
}
