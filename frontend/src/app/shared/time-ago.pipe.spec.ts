import { TimeAgoPipe } from './time-ago.pipe';

describe('TimeAgoPipe', () => {
  const pipe = new TimeAgoPipe();

  it('returns an empty string for null', () => {
    expect(pipe.transform(null)).toBe('');
  });

  it('formats past dates relatively', () => {
    const twoHoursAgo = new Date(Date.now() - 2 * 3600 * 1000);
    expect(pipe.transform(twoHoursAgo)).toBe('2 hours ago');
  });

  it('formats future dates', () => {
    const inThreeDays = new Date(Date.now() + 3 * 86400 * 1000 + 60_000);
    expect(pipe.transform(inThreeDays)).toBe('in 3 days');
  });

  it('says "just now" under a minute', () => {
    expect(pipe.transform(new Date())).toBe('Just now');
  });
});
