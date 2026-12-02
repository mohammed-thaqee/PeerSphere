package com.peersphere.learning.subject;

import com.peersphere.learning.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/subjects")
public class SubjectController {

    public record CreateSubjectRequest(@NotBlank @Size(max = 100) String name) {
    }

    public record SubjectResponse(UUID id, String name) {
        static SubjectResponse from(Subject s) {
            return new SubjectResponse(s.getId(), s.getName());
        }
    }

    private final SubjectRepository subjects;

    public SubjectController(SubjectRepository subjects) {
        this.subjects = subjects;
    }

    @GetMapping
    public List<SubjectResponse> list() {
        return subjects.findAll(Sort.by("name")).stream().map(SubjectResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SubjectResponse create(@Valid @RequestBody CreateSubjectRequest request) {
        String name = request.name().strip();
        if (subjects.existsByNameIgnoreCase(name)) {
            throw new ApiException(HttpStatus.CONFLICT, "Subject already exists");
        }
        return SubjectResponse.from(subjects.save(new Subject(name)));
    }
}
