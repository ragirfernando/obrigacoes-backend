package br.com.player.obrigacoes.shared.exception;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.InvalidFormatException;

/**
 * Centraliza o tratamento de erros da API. Toda resposta de erro segue o padrão RFC 7807 (ProblemDetail) com título
 * em português, detalhe legível, {@code instance} e {@code timestamp}; erros de validação trazem ainda o mapa
 * {@code erros} (campo → mensagem).
 *
 * <p>Estende ResponseEntityExceptionHandler para cobrir também os erros do próprio Spring MVC (JSON mal formado,
 * tipo inválido, parâmetro ausente, método não suportado, rota inexistente) e inclui um fallback que impede
 * vazamento de detalhes internos em erros inesperados.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final Map<Integer, String> TITULOS = Map.of(
            400, "Requisição inválida",
            404, "Recurso não encontrado",
            405, "Método não permitido",
            409, "Conflito",
            413, "Arquivo muito grande",
            415, "Tipo de conteúdo não suportado",
            422, "Regra de negócio violada",
            500, "Erro interno");

    private final String tamanhoMaximoArquivo;

    public GlobalExceptionHandler(
            @Value("${spring.servlet.multipart.max-file-size:10MB}") String tamanhoMaximoArquivo) {
        this.tamanhoMaximoArquivo = tamanhoMaximoArquivo;
    }

    // ---- exceções da aplicação ----

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail tratarNaoEncontrado(RecursoNaoEncontradoException ex, HttpServletRequest requisicao) {
        return problema(HttpStatus.NOT_FOUND, ex.getMessage(), requisicao);
    }

    @ExceptionHandler(ConflitoException.class)
    ProblemDetail tratarConflito(ConflitoException ex, HttpServletRequest requisicao) {
        return problema(HttpStatus.CONFLICT, ex.getMessage(), requisicao);
    }

    @ExceptionHandler(RegraNegocioException.class)
    ProblemDetail tratarRegraNegocio(RegraNegocioException ex, HttpServletRequest requisicao) {
        return problema(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage(), requisicao);
    }

    @ExceptionHandler(FiltroInvalidoException.class)
    ProblemDetail tratarFiltroInvalido(FiltroInvalidoException ex, HttpServletRequest requisicao) {
        ProblemDetail problema = comErros("Dados inválidos na requisição.", Map.of(ex.getCampo(), ex.getMessage()));
        padronizar(problema, requisicao);
        return problema;
    }

    @ExceptionHandler(ArquivoInvalidoException.class)
    ProblemDetail tratarArquivoInvalido(ArquivoInvalidoException ex, HttpServletRequest requisicao) {
        return problema(HttpStatus.BAD_REQUEST, ex.getMessage(), requisicao);
    }

    @ExceptionHandler(ArmazenamentoException.class)
    ProblemDetail tratarArmazenamento(ArmazenamentoException ex, HttpServletRequest requisicao) {
        LOG.error("Falha no armazenamento de arquivos", ex);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR,
                "Não foi possível processar o arquivo. Tente novamente mais tarde.", requisicao);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail tratarIntegridade(DataIntegrityViolationException ex, HttpServletRequest requisicao) {
        return problema(HttpStatus.CONFLICT,
                "Violação de integridade: já existe um registro com os mesmos dados únicos.", requisicao);
    }

    /** Rede de segurança: nunca expõe a mensagem ou o stack trace de erros inesperados. */
    @ExceptionHandler(Exception.class)
    ProblemDetail tratarInesperado(Exception ex, HttpServletRequest requisicao) {
        LOG.error("Erro inesperado", ex);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocorreu um erro inesperado. Tente novamente mais tarde.", requisicao);
    }

    // ---- exceções do Spring MVC ----

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> erros = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(erro -> erros.putIfAbsent(erro.getField(), erro.getDefaultMessage()));
        return resposta(ex, comErros("Dados inválidos na requisição.", erros), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> erros = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(resultado -> {
            String parametro = resultado.getMethodParameter().getParameterName();
            resultado.getResolvableErrors().forEach(erro ->
                    erros.putIfAbsent(parametro == null ? "parametro" : parametro, erro.getDefaultMessage()));
        });
        return resposta(ex, comErros("Dados inválidos na requisição.", erros), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detalhe = "Corpo da requisição ausente ou mal formatado.";
        Throwable causa = ex.getCause();
        if (causa instanceof InvalidFormatException formato) {
            String campo = formato.getPath().isEmpty() ? "corpo"
                    : formato.getPath().get(formato.getPath().size() - 1).getPropertyName();
            detalhe = valorInvalido(formato.getValue(), campo, formato.getTargetType());
        } else if (causa instanceof JacksonException) {
            detalhe = "O corpo da requisição não é um JSON válido ou possui campos com tipo incorreto.";
        }
        return resposta(ex, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detalhe), headers, status,
                request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        String parametro = ex instanceof MethodArgumentTypeMismatchException metodo
                ? metodo.getName() : ex.getPropertyName();
        String detalhe = valorInvalido(ex.getValue(), parametro == null ? "parâmetro" : parametro,
                ex.getRequiredType());
        return resposta(ex, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detalhe), headers, status,
                request);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException ex, HttpHeaders headers, HttpStatusCode status,
            WebRequest request) {
        return resposta(ex, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Parâmetro obrigatório '" + ex.getParameterName() + "' não informado."), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestPart(MissingServletRequestPartException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return resposta(ex, ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Parte obrigatória '" + ex.getRequestPartName() + "' não informada."), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(HttpRequestMethodNotSupportedException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detalhe = "Método " + ex.getMethod() + " não é suportado para este recurso.";
        if (ex.getSupportedHttpMethods() != null && !ex.getSupportedHttpMethods().isEmpty()) {
            detalhe += " Métodos aceitos: " + ex.getSupportedHttpMethods().stream()
                    .map(HttpMethod::name).collect(Collectors.joining(", ")) + ".";
        }
        return resposta(ex, ProblemDetail.forStatusAndDetail(HttpStatus.METHOD_NOT_ALLOWED, detalhe), headers,
                status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String detalhe = "Tipo de conteúdo "
                + (ex.getContentType() == null ? "ausente" : "'" + ex.getContentType() + "' não é suportado") + ".";
        if (!ex.getSupportedMediaTypes().isEmpty()) {
            detalhe += " Tipos aceitos: " + ex.getSupportedMediaTypes().stream()
                    .map(MediaType::toString).collect(Collectors.joining(", ")) + ".";
        }
        return resposta(ex, ProblemDetail.forStatusAndDetail(HttpStatus.UNSUPPORTED_MEDIA_TYPE, detalhe), headers,
                status, request);
    }

    @Override
    protected ResponseEntity<Object> handleNoResourceFoundException(NoResourceFoundException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return resposta(ex, ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                "Recurso não encontrado: /" + ex.getResourcePath()), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return resposta(ex, ProblemDetail.forStatusAndDetail(HttpStatus.CONTENT_TOO_LARGE,
                "O arquivo excede o tamanho máximo permitido de " + tamanhoMaximoArquivo + "."), headers,
                HttpStatus.CONTENT_TOO_LARGE, request);
    }

    /** Todo ProblemDetail gerado pelo próprio Spring também recebe o título em português e o timestamp. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        ResponseEntity<Object> resposta = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (resposta != null && resposta.getBody() instanceof ProblemDetail problema) {
            padronizar(problema, request instanceof ServletWebRequest web ? web.getRequest() : null);
        }
        return resposta;
    }

    // ---- apoio ----

    private ResponseEntity<Object> resposta(Exception ex, ProblemDetail problema, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        return handleExceptionInternal(ex, problema, headers, status, request);
    }

    private static ProblemDetail problema(HttpStatus status, String detalhe, HttpServletRequest requisicao) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        padronizar(problema, requisicao);
        return problema;
    }

    private static ProblemDetail comErros(String detalhe, Map<String, String> erros) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detalhe);
        problema.setProperty("erros", erros);
        return problema;
    }

    private static void padronizar(ProblemDetail problema, HttpServletRequest requisicao) {
        String titulo = TITULOS.get(problema.getStatus());
        if (titulo != null) {
            problema.setTitle(titulo);
        }
        if (problema.getInstance() == null && requisicao != null) {
            problema.setInstance(URI.create(requisicao.getRequestURI()));
        }
        if (problema.getProperties() == null || !problema.getProperties().containsKey("timestamp")) {
            problema.setProperty("timestamp", Instant.now().toString());
        }
    }

    /** Monta "Valor 'x' inválido para 'campo'", listando os valores aceitos quando o destino é um enum. */
    private static String valorInvalido(Object valor, String campo, Class<?> tipoEsperado) {
        String detalhe = "Valor '" + valor + "' inválido para '" + campo + "'.";
        if (tipoEsperado != null && tipoEsperado.isEnum()) {
            detalhe += " Valores aceitos: " + Arrays.stream(tipoEsperado.getEnumConstants())
                    .map(Object::toString).collect(Collectors.joining(", ")) + ".";
        }
        return detalhe;
    }
}
