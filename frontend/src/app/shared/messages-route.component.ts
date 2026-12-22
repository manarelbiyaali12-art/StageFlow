import { Component } from '@angular/core';
import { MessagesViewComponent } from './messages-view.component';

/** Lazy route wrappers: messaging code is not needed on the public landing page. */
@Component({ imports: [MessagesViewComponent], template: `<sf-messages-view base="/student/messages" />` })
export class StudentMessages {}
@Component({ imports: [MessagesViewComponent], template: `<sf-messages-view base="/recruiter/messages" />` })
export class RecruiterMessages {}
