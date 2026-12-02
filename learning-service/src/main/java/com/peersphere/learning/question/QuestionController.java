package com.peersphere.learning.question;

import com.peersphere.learning.common.CurrentUser;
import com.peersphere.learning.common.PageResponse;
import com.peersphere.learning.question.QuestionDtos.AnswerResponse;
import com.peersphere.learning.question.QuestionDtos.CreateAnswerRequest;
import com.peersphere.learning.question.QuestionDtos.CreateQuestionRequest;
import com.peersphere.learning.question.QuestionDtos.QuestionDetail;
import com.peersphere.learning.question.QuestionDtos.QuestionSummary;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api")
public class QuestionController {

    private final QuestionService service;

    public QuestionController(QuestionService service) {
        this.service = service;
    }

    @PostMapping("/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionDetail ask(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateQuestionRequest request) {
        return service.ask(CurrentUser.from(jwt).id(), request);
    }

    @GetMapping("/questions")
    public PageResponse<QuestionSummary> search(
            @RequestParam(name = "q", required = false) String text,
            @RequestParam(name = "subjectId", required = false) UUID subjectId,
            @RequestParam(name = "topic", required = false) String topic,
            @RequestParam(name = "solved", required = false) Boolean solved,
            @RequestParam(name = "sort", defaultValue = "RECENT") QuestionSort sort,
            @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.search(text, subjectId, topic, solved, sort, Math.max(page, 0));
    }

    @GetMapping("/questions/{id}")
    public QuestionDetail get(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.get(CurrentUser.from(jwt).id(), id);
    }

    @PostMapping("/questions/{id}/answers")
    @ResponseStatus(HttpStatus.CREATED)
    public AnswerResponse answer(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id,
                                 @Valid @RequestBody CreateAnswerRequest request) {
        return service.answer(CurrentUser.from(jwt).id(), id, request);
    }

    @PostMapping("/answers/{id}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accept(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        service.accept(CurrentUser.from(jwt).id(), id);
    }

    @PutMapping("/answers/{id}/vote")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void upvote(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        service.upvote(CurrentUser.from(jwt).id(), id);
    }

    @DeleteMapping("/answers/{id}/vote")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeVote(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        service.removeVote(CurrentUser.from(jwt).id(), id);
    }
}
