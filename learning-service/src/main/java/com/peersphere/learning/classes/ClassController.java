package com.peersphere.learning.classes;

import com.peersphere.learning.classes.ClassDtos.ClassDetail;
import com.peersphere.learning.classes.ClassDtos.ClassSummary;
import com.peersphere.learning.classes.ClassDtos.CreateClassRequest;
import com.peersphere.learning.classes.ClassDtos.EnrollmentResponse;
import com.peersphere.learning.common.CurrentUser;
import com.peersphere.learning.common.PageResponse;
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

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/classes")
public class ClassController {

    private final ClassService service;

    public ClassController(ClassService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClassDetail create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateClassRequest request) {
        return service.create(CurrentUser.from(jwt).id(), request);
    }

    @GetMapping
    public PageResponse<ClassSummary> search(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(name = "subjectId", required = false) UUID subjectId,
            @RequestParam(name = "status", required = false) ClassStatus status,
            @RequestParam(name = "view", defaultValue = "ALL") ClassView view,
            @RequestParam(name = "page", defaultValue = "0") int page) {
        return service.search(CurrentUser.from(jwt).id(), subjectId, status, view, Math.max(page, 0));
    }

    @GetMapping("/{id}")
    public ClassDetail get(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.get(CurrentUser.from(jwt).id(), id);
    }

    @PutMapping("/{id}/enrollment")
    public ClassDetail enroll(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.enroll(CurrentUser.from(jwt).id(), id);
    }

    @DeleteMapping("/{id}/enrollment")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        service.withdraw(CurrentUser.from(jwt).id(), id);
    }

    @GetMapping("/{id}/enrollments")
    public List<EnrollmentResponse> roster(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.roster(CurrentUser.from(jwt), id);
    }

    @PostMapping("/{id}/complete")
    public ClassDetail complete(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.complete(CurrentUser.from(jwt).id(), id);
    }

    @PostMapping("/{id}/cancel")
    public ClassDetail cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") UUID id) {
        return service.cancel(CurrentUser.from(jwt), id);
    }
}
